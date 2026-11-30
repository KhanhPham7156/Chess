package com.chess.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "chess.engine")
public record ChessEngineProperties(
        String stockfishPath,
        int maxConcurrentStockfish
) {
    public ChessEngineProperties {
        if (stockfishPath == null || stockfishPath.isBlank()) {
            stockfishPath = "resources/stockfish/stockfish-windows-x86-64-avx2.exe";
        }
        if (maxConcurrentStockfish <= 0) {
            maxConcurrentStockfish = 5;
        }
    }
}
