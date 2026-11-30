package com.chess.engine;

import com.chess.core.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ComputerPlayer implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(ComputerPlayer.class);

    public static final int TYPE_JAVA_BOT = 1;
    public static final int TYPE_STOCKFISH = 2;

    private int engineType;
    private final int difficultyLevel;
    private boolean fallbackUsed;

    private JavaChessEngine javaEngine;
    private StockfishEngine stockfishEngine;

    public ComputerPlayer(int engineType, int difficultyLevel) {
        this(engineType, difficultyLevel, StockfishEngine.DEFAULT_STOCKFISH_PATH);
    }

    public ComputerPlayer(int engineType, int difficultyLevel, String stockfishPath) {
        this.engineType = engineType;
        this.difficultyLevel = difficultyLevel;
        this.fallbackUsed = false;

        if (engineType == TYPE_JAVA_BOT) {
            this.javaEngine = new JavaChessEngine();
        } else if (engineType == TYPE_STOCKFISH) {
            try {
                this.stockfishEngine = new StockfishEngine(stockfishPath);
            } catch (Exception e) {
                log.warn("Could not start Stockfish at '{}'. Falling back to JavaBot. Reason: {}",
                        stockfishPath, e.getMessage());
                this.engineType = TYPE_JAVA_BOT;
                this.javaEngine = new JavaChessEngine();
                this.fallbackUsed = true;
            }
        }
    }

    public int getEngineType() {
        return engineType;
    }

    public boolean isFallbackUsed() {
        return fallbackUsed;
    }

    public Move getMove(Game game) {
        if (engineType == TYPE_JAVA_BOT) {
            int depth;
            if (difficultyLevel <= 5) {
                depth = 1;
            } else if (difficultyLevel <= 10) {
                depth = 2;
            } else if (difficultyLevel <= 15) {
                depth = 3;
            } else {
                depth = 4;
            }
            return javaEngine.getBestMove(game, depth);
        } else {
            if (stockfishEngine == null) {
                return null;
            }
            String fen = game.getBoard().toFEN();
            try {
                int depth = Math.max(1, difficultyLevel);
                String moveStr = stockfishEngine.getBestMove(fen, depth);
                return parseUCIMove(moveStr, game.getBoard());
            } catch (Exception e) {
                log.error("Stockfish failed to compute best move: {}", e.getMessage(), e);
                return null;
            }
        }
    }

    private Move parseUCIMove(String moveStr, Board board) {
        if (moveStr == null || moveStr.length() < 4) {
            return null;
        }

        int fromCol = moveStr.charAt(0) - 'a';
        int fromRow = '8' - moveStr.charAt(1);
        int toCol = moveStr.charAt(2) - 'a';
        int toRow = '8' - moveStr.charAt(3);

        char promotion = '\0';
        if (moveStr.length() > 4) {
            switch (moveStr.charAt(4)) {
                case 'q' -> promotion = 'Q';
                case 'r' -> promotion = 'R';
                case 'b' -> promotion = 'B';
                case 'n' -> promotion = 'N';
                default -> promotion = '\0';
            }
        }

        Piece piece = board.getPiece(fromRow, fromCol);
        if (piece instanceof King && Math.abs(toCol - fromCol) == 2) {
            return new Move(fromRow, fromCol, toRow, toCol, 'C');
        } else if (piece instanceof Pawn) {
            if (promotion != '\0') {
                return new Move(fromRow, fromCol, toRow, toCol, promotion);
            } else if (fromCol != toCol && board.getPiece(toRow, toCol) == null) {
                return new Move(fromRow, fromCol, toRow, toCol, 'E');
            }
        }
        return new Move(fromRow, fromCol, toRow, toCol);
    }

    @Override
    public void close() {
        if (stockfishEngine != null) {
            stockfishEngine.close();
            stockfishEngine = null;
        }
    }
}
