import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Multi-client TCP console chat server using standard java.net sockets.
 */
public class ChatServer {
    public static final int DEFAULT_PORT = 5000;

    private final int port;

    public ChatServer(int port) {
        this.port = port;
    }

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("ChatServer listening on port " + port + "...");
            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("Accepted connection from " + clientSocket.getRemoteSocketAddress());
            }
        } catch (IOException e) {
            System.err.println("Server error: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        new ChatServer(DEFAULT_PORT).start();
    }
}