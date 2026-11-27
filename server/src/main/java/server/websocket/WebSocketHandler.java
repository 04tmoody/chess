
package server.websocket;
import com.google.gson.Gson;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsCloseHandler;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsConnectHandler;
import io.javalin.websocket.WsMessageContext;
import io.javalin.websocket.WsMessageHandler;
import org.jetbrains.annotations.NotNull;
import service.AuthService;
import service.GameService;
import websocket.commands.UserGameCommand;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class WebSocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {

    private final GameService gameService;
    private final AuthService authService;
    private final Map<Integer,ConnectionManager> connections = new ConcurrentHashMap<>()ashMap<>();

    public WebSocketHandler(GameService gameService, AuthService authService) {
        this.gameService = gameService;
        this.authService = authService;
    }

    @Override
    public void handleClose(@NotNull WsCloseContext ctx) throws Exception {

    }

    @Override
    public void handleConnect(@NotNull WsConnectContext ctx) throws Exception {
        System.out.println("Websocket connected");
        ctx.enableAutomaticPings();
    }

    @Override
    public void handleMessage(@NotNull WsMessageContext ctx) throws Exception {
        UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);
        var connection = new Connection(ctx.session);
        switch (command.getCommandType()) {
            case CONNECT -> connect(command,connection);
            case MAKE_MOVE -> makeMove(command,connection);
            case LEAVE -> leave(command,connection);
            case RESIGN -> resign(command,connection);
        }
    }

    private void connect(UserGameCommand command, Connection connection) {}
    private void makeMove(UserGameCommand command, Connection connection) {}
    private void leave(UserGameCommand command, Connection connection) {}
    private void resign(UserGameCommand command, Connection connection) {}
}
