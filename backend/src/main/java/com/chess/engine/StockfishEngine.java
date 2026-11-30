package com.chess.engine;

import java.io.*;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class StockfishEngine implements AutoCloseable {
    public static final String DEFAULT_STOCKFISH_PATH = "resources/stockfish/stockfish-windows-x86-64-avx2.exe";

    private final String stockfishPath;
    private Process engineProcess;
    private BufferedReader processReader;
    private BufferedWriter processWriter;
    private Thread readerThread;
    private final BlockingQueue<String> outputQueue = new LinkedBlockingQueue<>();
    private volatile boolean isRunning = false;

    public StockfishEngine() throws IOException {
        this(DEFAULT_STOCKFISH_PATH);
    }

    public StockfishEngine(String stockfishPath) throws IOException {
        this.stockfishPath = (stockfishPath == null || stockfishPath.isBlank())
                ? DEFAULT_STOCKFISH_PATH
                : stockfishPath;
        startEngine();
    }

    private void startEngine() throws IOException {
        ProcessBuilder pb = new ProcessBuilder(stockfishPath);
        pb.redirectErrorStream(true);
        engineProcess = pb.start();

        processReader = new BufferedReader(new InputStreamReader(engineProcess.getInputStream()));
        processWriter = new BufferedWriter(new OutputStreamWriter(engineProcess.getOutputStream()));

        isRunning = true;
        readerThread = new Thread(this::readOutputLoop, "stockfish-reader");
        readerThread.setDaemon(true);
        readerThread.start();

        sendCommand("uci");
        if (waitForResponse("uciok", 5000) == null) {
            close();
            throw new IOException("Stockfish failed to initialize (no uciok)");
        }

        sendCommand("ucinewgame");
        sendCommand("isready");
        if (waitForResponse("readyok", 5000) == null) {
            close();
            throw new IOException("Stockfish failed to be ready (no readyok)");
        }
    }

    private void readOutputLoop() {
        try {
            String line;
            while (isRunning && (line = processReader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.startsWith("bestmove") || trimmed.equals("readyok") || trimmed.equals("uciok")) {
                    outputQueue.offer(trimmed);
                }
            }
        } catch (IOException ignored) {
            // Stream closed during shutdown
        }
    }

    private String waitForResponse(String expectedStart, long timeoutMs) {
        long startTime = System.currentTimeMillis();
        while (System.currentTimeMillis() - startTime < timeoutMs) {
            try {
                String line = outputQueue.poll(100, TimeUnit.MILLISECONDS);
                if (line != null && line.startsWith(expectedStart)) {
                    return line;
                }
                if (engineProcess != null && !engineProcess.isAlive()) {
                    return null;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        return null;
    }

    public String getBestMove(String fen, int searchDepth) throws IOException {
        if (engineProcess == null || !engineProcess.isAlive()) {
            restart();
        }
        outputQueue.clear();

        int moveTimeMs = Math.min(3000, 50 + (searchDepth * 100));

        try {
            sendCommand("position fen " + fen);
            sendCommand("go movetime " + moveTimeMs);
        } catch (IOException e) {
            restart();
            throw e;
        }

        String response = waitForResponse("bestmove", moveTimeMs + 3000);
        if (response == null) {
            try {
                sendCommand("stop");
                response = waitForResponse("bestmove", 1000);
            } catch (IOException ignored) {
            }
            if (response == null) {
                restart();
                throw new IOException("Stockfish did not return a move");
            }
        }

        String[] parts = response.split(" ");
        return parts.length > 1 ? parts[1] : null;
    }

    private void sendCommand(String command) throws IOException {
        if (processWriter == null) {
            throw new IOException("Engine not connected");
        }
        processWriter.write(command + "\n");
        processWriter.flush();
    }

    private void restart() throws IOException {
        close();
        startEngine();
    }

    @Override
    public synchronized void close() {
        isRunning = false;
        if (processWriter != null) {
            try {
                sendCommand("quit");
                processWriter.close();
            } catch (IOException ignored) {
            } finally {
                processWriter = null;
            }
        }
        if (processReader != null) {
            try {
                processReader.close();
            } catch (IOException ignored) {
            } finally {
                processReader = null;
            }
        }
        if (engineProcess != null) {
            engineProcess.destroyForcibly();
            engineProcess = null;
        }
    }
}
