# Java Console Chat (TCP Sockets)

A lightweight, real-time console chat application built with standard `java.net` TCP sockets and zero external dependencies (Java 17+).

## Project Structure

- `ChatServer.java` — Multi-client TCP server listening on port `5000` (configurable via CLI arg) using a bounded `ExecutorService` thread pool. Broadcasts messages to all other connected clients, logs join/leave events with timestamps, and handles disconnects gracefully.
- `ChatClient.java` — Console client that connects to `localhost:5000` (or a custom host/port), prompts for a username, listens for server messages on a background daemon thread, formats outgoing messages as `[Username]: message`, and supports `/quit` for a clean disconnect.

## Compile

```bash
javac ChatServer.java ChatClient.java
```

## Run

1. Start the server (in terminal 1):

```bash
java ChatServer
```

   Optional custom port:

```bash
java ChatServer 5050
```

2. Start one or more clients (in separate terminals):

```bash
java ChatClient
```

   Connect to a remote host (and optional custom port):

```bash
java ChatClient 192.168.1.10
java ChatClient 192.168.1.10 5050
```

3. Enter a username when prompted, type messages to broadcast to other connected clients, and type `/quit` to disconnect cleanly.
