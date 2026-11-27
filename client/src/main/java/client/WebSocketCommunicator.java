package client;

import com.google.gson.Gson;

import jakarta.websocket.*;
import websocket.commands.UserGameCommand;
import websocket.messages.*;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

import static websocket.commands.UserGameCommand.CommandType.*;
import static websocket.messages.ServerMessage.ServerMessageType.*;

public class WebSocketCommunicator extends Endpoint {

    Session session;
    ServerMessageObserver observer;

    public WebSocketCommunicator(String url, ServerMessageObserver observer) throws Exception {
        try {
            url = url.replace("http", "ws");
            URI socketURI = new URI(url + "/ws");
            this.observer = observer;

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, socketURI);

            // Set incoming message handler
            this.session.addMessageHandler(String.class, message -> {
                UserGameCommand command = new Gson().fromJson(message, UserGameCommand.class);
                switch (command.getCommandType()) {
                    case CONNECT -> handleConnect(message,session);
                    default -> {
                        String errorJson = new Gson().toJson(new ErrorMessage("Error: unknown command type"));
                        sendMessage(errorJson);
                    }
                }
            });
        } catch (DeploymentException | IOException | URISyntaxException ex) {
            throw new Exception("Error - "+ex.getMessage());
        }
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
    }

    private void sendMessage(String message) {
        try {
            session.getBasicRemote().sendText(message);
        } catch (IOException e) {
            System.err.println("Error sending WebSocket message: " + e.getMessage());
        }
    }

    private void handleConnect(String message, Session session) {

    }

    public void connect(String auth, int gameID) throws Exception {
        UserGameCommand command = new UserGameCommand(CONNECT, auth, gameID);
        sendMessage(new Gson().toJson(command));
    }

}