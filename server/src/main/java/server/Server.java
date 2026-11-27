package server;

import com.google.gson.Gson;
import dataaccess.DataAccessException;
import dataaccess.DatabaseManager;
import io.javalin.*;
import io.javalin.http.Context;
import model.request.*;
import model.result.*;
import server.websocket.WebSocketHandler;
import service.*;

import java.util.Map;

public class Server {

    private final AuthService authService = new AuthService();
    private final UserService userService = new UserService(authService);
    private final GameService gameService = new GameService(authService);
    private final Javalin javalin;
    private final WebSocketHandler webSocketHandler;

    public Server() {

        try {
            DatabaseManager.createDatabase();
            DatabaseManager.createTables();
        } catch (DataAccessException e) {
            throw new RuntimeException("Failed to initialize database: " + e.getMessage(),e);
        }

        webSocketHandler = new WebSocketHandler(gameService,authService);

        javalin = Javalin.create(config -> config.staticFiles.add("web"));

        javalin.delete("/db",this::clear);
        javalin.post("/user", this::register);
        javalin.post("/session", this::login);
        javalin.delete("/session",this::logout);
        javalin.get("/game",this::listGames);
        javalin.post("/game",this::createGame);
        javalin.put("/game",this::joinGame);
        javalin.ws("/ws", ws -> {
            ws.onConnect(webSocketHandler);
            ws.onMessage(webSocketHandler);
            ws.onClose(webSocketHandler);
        });
    }

    private void clear(Context ctx) throws DataAccessException {
        try {
            userService.clear();
            authService.clear();
            gameService.clear();
            ctx.status(200);
            ctx.result(new Gson().toJson(new Object()));
        } catch (DataAccessException e) {
            ctx.status(500);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        }
    }

    private void register(Context ctx) throws Exception {
        RegisterRequest req = new Gson().fromJson(ctx.body(), RegisterRequest.class);
        try {
            RegisterResult result = userService.register(req);
            ctx.status(200);
            ctx.result(new Gson().toJson(result));
        } catch (AlreadyTakenException e) {
            ctx.status(403);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (DataAccessException e) {
            ctx.status(500);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (Exception e) {
            ctx.status(400);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        }
    }

    private void login(Context ctx) {
        LoginRequest req = new Gson().fromJson(ctx.body(), LoginRequest.class);
        try {
            LoginResult result = userService.login(req);
            ctx.status(200);
            ctx.result(new Gson().toJson(result));
        } catch (AlreadyTakenException e) {
            ctx.status(403);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (UnauthorizedException e) {
            ctx.status(401);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (DataAccessException e) {
            ctx.status(500);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (Exception e) {
            ctx.status(400);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        }
    }

    private void logout(Context ctx) {
        String auth = ctx.header("Authorization");
        try {
            authService.logout(auth);
            ctx.status(200);
            ctx.result(new Gson().toJson(new Object()));
        } catch (UnauthorizedException e) {
            ctx.status(401);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (DataAccessException e) {
            ctx.status(500);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        }
    }

    private void listGames(Context ctx) {
        String auth = ctx.header("Authorization");
        try {
            ListGamesResult result = gameService.listGames(auth);
            ctx.status(200);
            ctx.result(new Gson().toJson(result));
        } catch (UnauthorizedException e) {
            ctx.status(401);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (DataAccessException e) {
            ctx.status(500);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        }
    }

    private void createGame(Context ctx) {
        CreateGameRequest req = new Gson().fromJson(ctx.body(), CreateGameRequest.class);
        String auth = ctx.header("Authorization");
        try {
            CreateGameResult result = gameService.createGame(req,auth);
            ctx.status(200);
            ctx.result(new Gson().toJson(result));
        } catch (UnauthorizedException e) {
            ctx.status(401);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (DataAccessException e) {
            ctx.status(500);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (Exception e) {
            ctx.status(400);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        }
    }

    private void joinGame(Context ctx) {
        JoinGameRequest req = new Gson().fromJson(ctx.body(), JoinGameRequest.class);
        String auth = ctx.header("Authorization");
        try {
            gameService.joinGame(req,auth);
            ctx.status(200);
            ctx.result(new Gson().toJson(new Object()));
        } catch (UnauthorizedException e) {
            ctx.status(401);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (AlreadyTakenException e) {
            ctx.status(403);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (DataAccessException e) {
            ctx.status(500);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        } catch (Exception e) {
            ctx.status(400);
            ctx.result(new Gson().toJson(Map.of("message", e.getMessage())));
        }
    }

    public int run(int desiredPort) {
        javalin.start(desiredPort);
        return javalin.port();
    }

    public void stop() {
        javalin.stop();
    }
}
