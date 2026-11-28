
package server.websocket;
import chess.ChessGame;
import com.google.gson.Gson;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsCloseHandler;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsConnectHandler;
import io.javalin.websocket.WsMessageContext;
import io.javalin.websocket.WsMessageHandler;
import model.GameData;
import org.jetbrains.annotations.NotNull;
import service.AuthService;
import service.GameService;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class WebSocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {

    private final GameService gameService;
    private final AuthService authService;
    private final Map<Integer,ConnectionManager> connections = new ConcurrentHashMap<>();

    public WebSocketHandler(GameService gameService, AuthService authService) {
        this.gameService = gameService;
        this.authService = authService;
    }

    @Override
    public void handleClose(@NotNull WsCloseContext ctx) throws Exception {
        var connection = new Connection(ctx.session);
        for (ConnectionManager cm : connections.values()) {
            cm.remove(connection);
        }
    }

    @Override
    public void handleConnect(@NotNull WsConnectContext ctx) throws Exception {
        ctx.enableAutomaticPings();
    }

    @Override
    public void handleMessage(@NotNull WsMessageContext ctx) throws Exception {
        var connection = new Connection(ctx.session);
        try {
            UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);
            switch (command.getCommandType()) {
                case CONNECT -> connect(command, connection);
                case MAKE_MOVE -> makeMove(command, connection);
                case LEAVE -> leave(command, connection);
                case RESIGN -> resign(command, connection);
            }
        }  catch (Exception e) {
            String message = e.getMessage();
            if (message == null) {
                message = "Invalid command";
            }
            if (!message.toLowerCase(Locale.ROOT).contains("error")) {
                message = "Error: " + message;
            }
            connection.send(new Gson().toJson(new ErrorMessage(message)));
        }
    }

    private ConnectionManager getConnectionManager(int gameID, Connection connection) throws Exception {
        if (!connections.containsKey(gameID)) {
            throw new Exception("Error: Game Session Does Not Exist");
        }
        ConnectionManager manager = connections.get(gameID);
        if (!manager.contains(connection)) {
            throw new Exception("Error: Not Connected to Session");
        }
        return manager;
    }

    private void connect(UserGameCommand command, Connection connection) throws Exception {
        String auth = command.getAuthToken();
        int gameID = command.getGameID();
        GameData gameData = gameService.connect(auth,gameID);
        String username = authService.username(auth);
        if (!connections.containsKey(gameID)) {
            connections.put(gameID,new ConnectionManager());
        }
        ConnectionManager manager = connections.get(gameID);
        manager.add(connection,username);
        ServerMessage message = new LoadGameMessage(gameData.game());
        connection.send(new Gson().toJson(message));
        String joinMessage = username + " joined";
        if (username.equals(gameData.whiteUsername())) {
            joinMessage += " as WHITE";
        } else if (username.equals(gameData.blackUsername())) {
            joinMessage += " as BLACK";
        } else {
            joinMessage += " as an observer";
        }
        ServerMessage notification = new NotificationMessage(joinMessage);
        manager.broadcastAll(connection,notification);
    }

    private void makeMove(UserGameCommand command, Connection connection) throws Exception {
        String auth = command.getAuthToken();
        int gameID = command.getGameID();

        String username = authService.username(auth);

        ConnectionManager manager = getConnectionManager(gameID, connection);
        GameData gameData = gameService.makeMove(auth, gameID, command.getMove());

        ServerMessage gameMessage = new LoadGameMessage(gameData.game());

        String moveMessage = username + " made a move: "+command.getMove().toString();
        ServerMessage notification = new NotificationMessage(moveMessage);

        String eventMessage = null;
        ChessGame game = gameData.game();
        if (game.isInCheckmate(game.getTeamTurn())) {
            eventMessage = "Checkmate! Game Over!";
        } else if (game.isInStalemate(game.getTeamTurn())) {
            eventMessage = "Stalemate! Game Over!";
        } else if (game.isInCheck(game.getTeamTurn())) {
            eventMessage = "Check!";
        }
        String eventUser = switch (game.getTeamTurn())  {
            case ChessGame.TeamColor.WHITE -> gameData.whiteUsername();
            case ChessGame.TeamColor.BLACK -> gameData.blackUsername();
        };
        if (eventUser==null) {
            eventUser = game.getTeamTurn().toString();
        }

        manager.broadcastAll(gameMessage);
        manager.broadcastAll(connection,notification);

        if (eventMessage != null) {
            manager.broadcastAll(new NotificationMessage(eventUser + " is in " + eventMessage));
        }
    }

    private void leave(UserGameCommand command, Connection connection) throws Exception {
        String auth = command.getAuthToken();
        int gameID = command.getGameID();

        String username = authService.username(auth);

        ConnectionManager manager = getConnectionManager(gameID, connection);
        gameService.leave(auth, gameID);

        ServerMessage message = new NotificationMessage(username+" left the game...");
        manager.broadcastAll(connection,message);

        manager.remove(connection);
    }

    private void resign(UserGameCommand command, Connection connection) throws Exception {
        String auth = command.getAuthToken();
        int gameID = command.getGameID();

        String username = authService.username(auth);

        ConnectionManager manager = getConnectionManager(gameID, connection);
        gameService.resign(auth, gameID);

        ServerMessage message = new NotificationMessage(username+" resigned! Game Over!");
        manager.broadcastAll(message);
    }
}
