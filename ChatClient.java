import java.io.IOException;
import java.net.Socket;

/**
 * Console TCP chat client using standard java.net sockets.
 */
public class ChatClient {
    public static final String DEFAULT_HOST = "localhost";
    public static final int DEFAULT_PORT = 5000;

    private final String host;
    private final int port;

    public ChatClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void start() {
        try (Socket socket = new Socket(host, port)) {
            System.out.println("Connected to chat server at " + host + ":" + port);
        } catch (IOException e) {
            System.err.println("Could not connect to server: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        new ChatClient(DEFAULT_HOST, DEFAULT_PORT).start();
    }
}