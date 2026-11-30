package com.chess;

import com.chess.config.ChessEngineProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ChessApplicationTests {

    @Autowired
    private ChessEngineProperties engineProperties;

    @Test
    void contextLoadsAndBindsEngineProperties() {
        assertNotNull(engineProperties);
        assertNotNull(engineProperties.stockfishPath());
        assertFalse(engineProperties.stockfishPath().isBlank());
        assertTrue(engineProperties.maxConcurrentStockfish() > 0);
    }
}
