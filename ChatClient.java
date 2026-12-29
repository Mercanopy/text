import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Console TCP chat client using standard java.net sockets.
 */
public class ChatClient {
    public static final String DEFAULT_HOST = "localhost";
    public static final int DEFAULT_PORT = 5000;

    private final String host;
    private final int port;
    private volatile Socket socket;
    private volatile BufferedReader in;
    private volatile PrintWriter out;
    private volatile boolean running = true;

    public ChatClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void start() {
        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            this.socket = new Socket(host, port);
            this.in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            this.out = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            System.out.println("Connected to chat server at " + host + ":" + port);
            String username = promptUsername(scanner);
            if (username.isEmpty()) {
                return;
            }
            out.println(username);

            Thread listenerThread = new Thread(this::listenForMessages, "chat-listener");
            listenerThread.setDaemon(true);
            listenerThread.start();

            while (running && scanner.hasNextLine()) {
                String message = scanner.nextLine();
                if (!running) {
                    break;
                }
                if (!message.isBlank()) {
                    out.println(formatMessage(username, message.trim()));
                }
            }
        } catch (IOException e) {
            System.err.println("Could not connect to server: " + e.getMessage());
        }
    }

    private void listenForMessages() {
        try {
            String serverMessage;
            while (running && (serverMessage = in.readLine()) != null) {
                System.out.println(serverMessage);
            }
            if (running) {
                System.out.println("\nDisconnected from server.");
                running = false;
            }
        } catch (IOException e) {
            if (running) {
                System.err.println("\nConnection lost: " + e.getMessage());
                running = false;
            }
        }
    }

    private String formatMessage(String username, String message) {
        return "[" + username + "]: " + message;
    }

    private String promptUsername(Scanner scanner) {
        while (true) {
            System.out.print("Enter your username: ");
            if (!scanner.hasNextLine()) {
                return "";
            }
            String input = scanner.nextLine().trim();
            if (!input.isEmpty()) {
                return input;
            }
            System.out.println("Username cannot be empty. Please try again.");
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
        String host = args.length > 0 && !args[0].isBlank() ? args[0].trim() : DEFAULT_HOST;
        int port = DEFAULT_PORT;
        if (args.length > 1) {
            try {
                port = parsePort(args[1]);
            } catch (IllegalArgumentException e) {
                System.err.println(e.getMessage());
                System.err.println("Usage: java ChatClient [host] [port]");
                System.exit(1);
            }
        }
        new ChatClient(host, port).start();
    }
}