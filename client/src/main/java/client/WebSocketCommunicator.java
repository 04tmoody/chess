package client;

import chess.ChessMove;
import com.google.gson.Gson;

import jakarta.websocket.*;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

import static websocket.commands.UserGameCommand.CommandType.*;

public class WebSocketCommunicator extends Endpoint {

    private final Session session;
    private final ServerMessageObserver observer;

    public WebSocketCommunicator(String url, ServerMessageObserver observer) throws Exception {
        try {
            url = url.replace("http", "ws");
            URI socketURI = new URI(url + "/ws");
            this.observer = observer;

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, socketURI);

            // Set incoming message handler
            this.session.addMessageHandler(String.class, message -> {
                ServerMessage serverMessage = new Gson().fromJson(message, ServerMessage.class);
                switch (serverMessage.getServerMessageType()) {
                    case LOAD_GAME -> this.observer.notify(new Gson().fromJson(message, LoadGameMessage.class));
                    case NOTIFICATION -> this.observer.notify(new Gson().fromJson(message, NotificationMessage.class));
                    case ERROR -> this.observer.notify(new Gson().fromJson(message, ErrorMessage.class));
                }
            });
        } catch (DeploymentException | IOException | URISyntaxException ex) {
            throw new Exception("Error: "+ex.getMessage());
        }
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
    }

    private void sendMessage(UserGameCommand command) throws Exception {
        try {
            this.session.getBasicRemote().sendText(new Gson().toJson(command));
        } catch (IOException ex) {
            throw new Exception("Error: "+ex.getMessage());
        }
    }

    public void connect(String auth, int gameID) throws Exception {
        sendMessage(new UserGameCommand(CONNECT, auth, gameID));
    }

    public void makeMove(String auth, int gameID, ChessMove move) throws Exception {
        sendMessage(new UserGameCommand(MAKE_MOVE, auth, gameID, move));
    }

    public void leave(String auth, int gameID) throws Exception {
        sendMessage(new UserGameCommand(LEAVE, auth, gameID));
    }

    public void resign(String auth, int gameID) throws Exception {
        sendMessage(new UserGameCommand(RESIGN, auth, gameID));
    }

    public void close() throws Exception {
        session.close();
    }

}