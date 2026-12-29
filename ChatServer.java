import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Multi-client TCP console chat server using standard java.net sockets.
 */
public class ChatServer {
    public static final int DEFAULT_PORT = 5000;
    private static final int MAX_CLIENTS = 100;
    private static final String QUIT_COMMAND = "/quit";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final int port;
    private final Set<ClientHandler> clients;
    private final ExecutorService clientPool;
    private volatile boolean running = true;
    private volatile ServerSocket serverSocket;

    public ChatServer(int port) {
        this.port = port;
        this.clients = ConcurrentHashMap.newKeySet();
        this.clientPool = Executors.newFixedThreadPool(MAX_CLIENTS);
    }

    public void start() {
        Runtime.getRuntime().addShutdownHook(new Thread(this::stop, "server-shutdown"));

        try (ServerSocket socket = new ServerSocket(port)) {
            this.serverSocket = socket;
            log("ChatServer listening on port " + port + " (max clients: " + MAX_CLIENTS + ")...");
            while (running) {
                Socket clientSocket = socket.accept();
                if (clients.size() >= MAX_CLIENTS) {
                    rejectClient(clientSocket, "[Server]: Server is full. Please try again later.");
                    continue;
                }
                ClientHandler handler = new ClientHandler(clientSocket);
                try {
                    clientPool.submit(handler);
                } catch (RejectedExecutionException e) {
                    rejectClient(clientSocket, "[Server]: Server is shutting down.");
                }
            }
        } catch (IOException e) {
            if (running) {
                logError("Server error: " + e.getMessage());
            }
        } finally {
            stop();
        }
    }

    public synchronized void stop() {
        if (!running && clientPool.isShutdown()) {
            return;
        }
        running = false;
        log("Shutting down ChatServer...");

        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
                // Closing server socket to unblock accept().
            }
        }

        for (ClientHandler client : clients) {
            client.sendMessage("[Server]: Server is shutting down.");
            client.close();
        }
        clients.clear();

        clientPool.shutdown();
        try {
            if (!clientPool.awaitTermination(5, TimeUnit.SECONDS)) {
                clientPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            clientPool.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log("ChatServer stopped.");
    }

    private void rejectClient(Socket socket, String reason) {
        log("REJECTED: " + socket.getRemoteSocketAddress() + " (" + reason + ")");
        try (Socket closing = socket;
             PrintWriter out = new PrintWriter(
                     new OutputStreamWriter(closing.getOutputStream(), StandardCharsets.UTF_8), true)) {
            out.println(reason);
        } catch (IOException ignored) {
            // Best-effort rejection notice.
        }
    }

    private void addClient(ClientHandler client) {
        clients.add(client);
        log("JOIN: " + client.getDisplayName() + " (" + client.remoteAddress
                + ") | Active clients: " + clients.size());
        client.sendMessage("[Server]: Welcome, " + client.getDisplayName() + "! Type /quit to leave.");
        broadcast("[Server]: " + client.getDisplayName() + " has joined the chat.", client);
    }

    private void removeClient(ClientHandler client) {
        if (clients.remove(client)) {
            log("LEAVE: " + client.getDisplayName() + " (" + client.remoteAddress
                    + ") | Active clients: " + clients.size());
            broadcast("[Server]: " + client.getDisplayName() + " has left the chat.", client);
        }
    }

    private void broadcast(String message, ClientHandler sender) {
        for (ClientHandler client : clients) {
            if (client != sender && !client.sendMessage(message)) {
                removeClient(client);
                client.close();
            }
        }
    }

    private String sanitizeUsername(String rawUsername, int clientPort) {
        if (rawUsername == null) {
            return "Guest-" + clientPort;
        }
        String cleaned = rawUsername.trim();
        return cleaned.isEmpty() ? "Guest-" + clientPort : cleaned;
    }

    private void log(String message) {
        System.out.println("[" + LocalTime.now().format(TIME_FORMAT) + "] " + message);
    }

    private void logError(String message) {
        System.err.println("[" + LocalTime.now().format(TIME_FORMAT) + "] ERROR: " + message);
    }

    private final class ClientHandler implements Runnable {
        private final Socket socket;
        private final String remoteAddress;
        private final Object writeLock = new Object();
        private PrintWriter out;
        private String username;

        ClientHandler(Socket socket) {
            this.socket = socket;
            this.remoteAddress = socket.getRemoteSocketAddress().toString();
        }

        @Override
        public void run() {
            try (BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                 PrintWriter writer = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {
                synchronized (writeLock) {
                    this.out = writer;
                }

                String initialLine = in.readLine();
                if (initialLine == null) {
                    return;
                }
                this.username = sanitizeUsername(initialLine, socket.getPort());
                addClient(this);

                String line;
                while ((line = in.readLine()) != null) {
                    if (QUIT_COMMAND.equalsIgnoreCase(line.trim())) {
                        break;
                    }
                    if (line.trim().isEmpty()) {
                        continue;
                    }
                    broadcast(line, this);
                }
            } catch (SocketException e) {
                if (running) {
                    log("Client disconnected unexpectedly: " + getDisplayName());
                }
            } catch (IOException e) {
                if (running) {
                    log("I/O error with " + getDisplayName() + ": " + e.getMessage());
                }
            } finally {
                removeClient(this);
                close();
            }
        }

        boolean sendMessage(String message) {
            synchronized (writeLock) {
                if (out == null || socket.isClosed()) {
                    return false;
                }
                out.println(message);
                return !out.checkError();
            }
        }

        String getDisplayName() {
            return username != null ? username : remoteAddress;
        }

        void close() {
            try {
                if (!socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException ignored) {
                // Socket already closed or shutting down.
            }
        }
    }

    private static int parsePort(String rawPort) {
        try {
            int parsed = Integer.parseInt(rawPort);
            if (parsed < 1 || parsed > 65535) {
                throw new IllegalArgumentException("Port must be between 1 and 65535.");
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid port number: " + rawPort, e);
        }
    }

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = parsePort(args[0]);
            } catch (IllegalArgumentException e) {
                System.err.println(e.getMessage());
                System.err.println("Usage: java ChatServer [port]");
                System.exit(1);
            }
        }
        new ChatServer(port).start();
    }
}