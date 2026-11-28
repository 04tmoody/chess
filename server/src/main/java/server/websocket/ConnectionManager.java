package server.websocket;

import com.google.gson.Gson;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ConnectionManager {
    private final Map<Connection, String> connections = new ConcurrentHashMap<>();

    public void add(Connection connection, String connectionName) {
        connections.put(connection, connectionName);
    }

    public String remove(Connection connection) {
        return connections.remove(connection);
    }

    public void broadcastAll(ServerMessage message) {
        broadcastAll(null, message);
    }

    public void broadcastAll(Connection excludeConnection, ServerMessage message) {
        String msg = new Gson().toJson(message);

        for (Connection connection : connections.keySet()) {
            if (connection.equals(excludeConnection)) {
                continue;
            }
            if (!connection.isOpen()) {
                connections.remove(connection);
                continue;
            }
            try {
                connection.send(msg);
            } catch (IOException ex) {
                connections.remove(connection);
            }
        }
    }

    public boolean contains(Connection connection) {
        return connections.containsKey(connection);
    }
}