package com.chess.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GameRulesTest {

    private void clearBoard(Board board) {
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                board.setPiece(r, c, null);
            }
        }
    }

    @Test
    void initialBoardGeneratesStandardStartingFEN() {
        Game game = new Game();
        assertEquals("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", game.getBoard().toFEN());
        assertTrue(game.isWhiteTurn());
        assertFalse(game.isGameOver());
    }

    @Test
    void enforcesTurnOrderAndRejectsIllegalMoves() {
        Game game = new Game();

        // Black cannot move on White's turn
        assertFalse(game.makeMove(new Move(1, 4, 3, 4)));
        assertTrue(game.isWhiteTurn());

        // White plays e2 -> e4
        assertTrue(game.makeMove(new Move(6, 4, 4, 4)));
        assertFalse(game.isWhiteTurn());

        // White cannot move twice in a row
        assertFalse(game.makeMove(new Move(6, 3, 4, 3)));
    }

    @Test
    void detectsScholarsMateCheckmate() {
        Game game = new Game();

        // 1. e4 e5
        assertTrue(game.makeMove(new Move(6, 4, 4, 4)));
        assertTrue(game.makeMove(new Move(1, 4, 3, 4)));
        // 2. Qh5 Nc6
        assertTrue(game.makeMove(new Move(7, 3, 3, 7)));
        assertTrue(game.makeMove(new Move(0, 1, 2, 2)));
        // 3. Bc4 Nf6
        assertTrue(game.makeMove(new Move(7, 5, 4, 2)));
        assertTrue(game.makeMove(new Move(0, 6, 2, 5)));
        // 4. Qxf7#
        assertTrue(game.makeMove(new Move(3, 7, 1, 5)));

        assertTrue(game.isGameOver());
        assertTrue(game.isCheckmate());
        assertEquals("White wins by checkmate!", game.getGameStatus());
    }

    @Test
    void detectsStalemate() {
        Game game = new Game();
        Board board = game.getBoard();
        clearBoard(board);

        // Black King at a8 (0,0), White King at c7 (1,2), White Queen moves from c5 (3,2) to b6 (2,1) -> stalemate
        board.setPiece(0, 0, new King(false, 0, 0));
        board.setPiece(1, 2, new King(true, 1, 2));
        board.setPiece(3, 2, new Queen(true, 3, 2));

        assertTrue(game.makeMove(new Move(3, 2, 2, 1)));
        assertFalse(game.isInCheck());
        assertTrue(game.isGameOver());
        assertTrue(game.isStalemate());
        assertEquals("Game drawn by stalemate!", game.getGameStatus());
    }

    @Test
    void supportsKingsideAndQueensideCastling() {
        Game game = new Game();
        Board board = game.getBoard();
        clearBoard(board);

        // White King e1 (7,4), Kingside Rook h1 (7,7); Black King e8 (0,4), Queenside Rook a8 (0,0)
        board.setPiece(7, 4, new King(true, 7, 4));
        board.setPiece(7, 7, new Rook(true, 7, 7));
        board.setPiece(0, 4, new King(false, 0, 4));
        board.setPiece(0, 0, new Rook(false, 0, 0));

        // White castles kingside (e1 -> g1)
        assertTrue(game.makeMove(new Move(7, 4, 7, 6, 'C')));
        assertInstanceOf(King.class, board.getPiece(7, 6));
        assertInstanceOf(Rook.class, board.getPiece(7, 5));
        assertNull(board.getPiece(7, 7));

        // Black castles queenside (e8 -> c8)
        assertTrue(game.makeMove(new Move(0, 4, 0, 2, 'C')));
        assertInstanceOf(King.class, board.getPiece(0, 2));
        assertInstanceOf(Rook.class, board.getPiece(0, 3));
        assertNull(board.getPiece(0, 0));
    }

    @Test
    void supportsEnPassantCapture() {
        Game game = new Game();
        Board board = game.getBoard();

        // 1. e4 a6 2. e5 d5 3. exd6 (en passant)
        assertTrue(game.makeMove(new Move(6, 4, 4, 4))); // e4
        assertTrue(game.makeMove(new Move(1, 0, 2, 0))); // a6
        assertTrue(game.makeMove(new Move(4, 4, 3, 4))); // e5
        assertTrue(game.makeMove(new Move(1, 3, 3, 3))); // d5

        // En passant capture e5 -> d6
        assertTrue(game.makeMove(new Move(3, 4, 2, 3, 'E')));
        assertInstanceOf(Pawn.class, board.getPiece(2, 3));
        assertTrue(board.getPiece(2, 3).isWhite());
        assertNull(board.getPiece(3, 3)); // Captured black pawn removed
    }

    @ParameterizedTest
    @CsvSource({
            "Q, wQ",
            "R, wR",
            "B, wB",
            "N, wN"
    })
    void supportsPawnPromotionToAllFourPieces(char promotionChar, String expectedSymbol) {
        Game game = new Game();
        Board board = game.getBoard();
        clearBoard(board);

        board.setPiece(7, 4, new King(true, 7, 4));
        board.setPiece(0, 4, new King(false, 0, 4));
        board.setPiece(1, 0, new Pawn(true, 1, 0));

        assertTrue(game.makeMove(new Move(1, 0, 0, 0, promotionChar)));
        Piece promoted = board.getPiece(0, 0);
        assertNotNull(promoted);
        assertEquals(expectedSymbol, promoted.getSymbol());
    }

    @Test
    void pinnedRookCanOnlyMoveAlongPinRay() {
        Game game = new Game();
        Board board = game.getBoard();
        clearBoard(board);

        // White King e1 (7,4), White Rook e4 (4,4) pinned by Black Rook e8 (0,4)
        board.setPiece(7, 4, new King(true, 7, 4));
        Rook pinnedRook = new Rook(true, 4, 4);
        board.setPiece(4, 4, pinnedRook);
        board.setPiece(0, 4, new Rook(false, 0, 4));
        board.setPiece(0, 0, new King(false, 0, 0));

        assertTrue(board.isPinned(pinnedRook));
        List<Move> moves = pinnedRook.getValidMoves(board);

        // All legal moves must stay on column 4
        assertFalse(moves.isEmpty());
        assertTrue(moves.stream().allMatch(m -> m.getToCol() == 4));
        // Can capture the pinning rook at (0, 4)
        assertTrue(moves.contains(new Move(4, 4, 0, 4)));
        // Cannot move horizontally off the pin file
        assertFalse(game.makeMove(new Move(4, 4, 4, 5)));
    }
}
