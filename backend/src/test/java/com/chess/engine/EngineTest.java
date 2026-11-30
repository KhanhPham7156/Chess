package com.chess.engine;

import com.chess.core.Game;
import com.chess.core.Move;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EngineTest {

    @Test
    void javaChessEngineComputesLegalOpeningMove() {
        Game game = new Game();
        JavaChessEngine engine = new JavaChessEngine();

        Move bestMove = engine.getBestMove(game, 1);
        assertNotNull(bestMove);
        assertTrue(game.makeMove(bestMove));
    }

    @Test
    void computerPlayerFallsBackToJavaBotWhenStockfishPathInvalid() {
        try (ComputerPlayer bot = new ComputerPlayer(ComputerPlayer.TYPE_STOCKFISH, 1, "nonexistent/stockfish-binary")) {
            assertTrue(bot.isFallbackUsed());
            assertEquals(ComputerPlayer.TYPE_JAVA_BOT, bot.getEngineType());

            Game game = new Game();
            Move move = bot.getMove(game);
            assertNotNull(move);
            assertTrue(game.makeMove(move));
        }
    }
}
