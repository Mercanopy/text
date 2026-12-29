import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Multi-client TCP console chat server using standard java.net sockets.
 */
public class ChatServer {
    public static final int DEFAULT_PORT = 5000;
    private static final int MAX_CLIENTS = 100;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final int port;
    private final ExecutorService clientPool;

    public ChatServer(int port) {
        this.port = port;
        this.clientPool = Executors.newFixedThreadPool(MAX_CLIENTS);
    }

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            log("ChatServer listening on port " + port + " (max clients: " + MAX_CLIENTS + ")...");
            while (true) {
                Socket clientSocket = serverSocket.accept();
                log("Accepted connection from " + clientSocket.getRemoteSocketAddress());
            }
        } catch (IOException e) {
            logError("Server error: " + e.getMessage());
        } finally {
            clientPool.shutdown();
        }
    }

    private void log(String message) {
        System.out.println("[" + LocalTime.now().format(TIME_FORMAT) + "] " + message);
    }

    private void logError(String message) {
        System.err.println("[" + LocalTime.now().format(TIME_FORMAT) + "] ERROR: " + message);
    }

    public static void main(String[] args) {
        new ChatServer(DEFAULT_PORT).start();
    }
}