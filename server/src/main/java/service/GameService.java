package service;

import chess.ChessGame;
import chess.ChessMove;
import dataaccess.DataAccessException;
import dataaccess.GameDao;
import dataaccess.sql.DatabaseGameDao;
import model.GameData;
import model.request.CreateGameRequest;
import model.request.JoinGameRequest;
import model.result.*;

public class GameService {
    private final GameDao gameDao = new DatabaseGameDao();
    private final AuthService authService;

    public GameService(AuthService authService) {
        this.authService = authService;
    }

    public ListGamesResult listGames(String auth) throws UnauthorizedException, DataAccessException {
        if (!authService.authorized(auth)) {
            throw new UnauthorizedException("Error: unauthorized");
        }
        return new ListGamesResult(gameDao.listGames());
    }

    public CreateGameResult createGame(CreateGameRequest req, String auth) throws Exception {
        if (req == null || req.gameName() == null) {
            throw new Exception("Error: bad request");
        }
        if (!authService.authorized(auth)) {
            throw new UnauthorizedException("Error: unauthorized");
        }
        GameData newGame = gameDao.createGame(null,null,req.gameName(),new ChessGame());
        return new CreateGameResult(newGame.gameID());
    }

    public void joinGame(JoinGameRequest req, String auth) throws Exception {
        if (req == null || req.playerColor() == null || req.gameID() == null || gameDao.getGame(req.gameID()) == null) {
            throw new Exception("Error: bad request");
        }
        if (!authService.authorized(auth)) {
            throw new UnauthorizedException("Error: unauthorized");
        }
        String username = authService.username(auth);
        GameData game = gameDao.getGame(req.gameID());
        String currentPlayerUsername = switch (req.playerColor()) {
            case "WHITE" -> game.whiteUsername();
            case "BLACK" -> game.blackUsername();
            default -> throw new Exception("Error: bad request");
        };
        if (currentPlayerUsername!=null) {
            throw new AlreadyTakenException("Error: already taken");
        }
        String whiteUsername = game.whiteUsername();
        String blackUsername = game.blackUsername();
        if (req.playerColor().equals("WHITE")) {
            whiteUsername = username;
        } else {
            blackUsername = username;
        }
        gameDao.updateGame(game.gameID(),whiteUsername,blackUsername,game.gameName(),game.game());
    }

    public void clear() throws DataAccessException {
        gameDao.clear();
    }

    public GameData connect(String auth, int gameID) throws Exception {
        if (!authService.authorized(auth)) {
            throw new UnauthorizedException("Error: unauthorized");
        }
        GameData game = gameDao.getGame(gameID);
        if (game == null) {
            throw new Exception("Error: bad request");
        }
        return game;
    }

    public GameData makeMove(String auth, int gameID, ChessMove move) throws Exception {
        GameData gameData = connect(auth, gameID);
        String username = authService.username(auth);
        ChessGame game = gameData.game();
        ChessGame.TeamColor turn = game.getTeamTurn();
        boolean isWhite = username.equals(gameData.whiteUsername());
        boolean isBlack = username.equals(gameData.blackUsername());
        if (!(isWhite || isBlack)) {
            throw new Exception("Error: Observer Trying to Move");
        }
        if ((turn==ChessGame.TeamColor.WHITE && !isWhite) || (turn==ChessGame.TeamColor.BLACK && !isBlack)) {
            throw new Exception("Error: Moving out of Turn");
        }
        if (game.isGameOver()) {
            throw new Exception("Error: Moving after Game Ended");
        }
        game.makeMove(move);
        ChessGame.TeamColor nextTurn = game.getTeamTurn();
        if (game.isInCheckmate(nextTurn) || game.isInStalemate(nextTurn)) {
            game.setGameOver(true);
        }
        gameDao.updateGame(gameData.gameID(),gameData.whiteUsername(),gameData.blackUsername(),gameData.gameName(),game);
        return gameData;
    }

    public GameData resign(String auth, int gameID) throws Exception {
        GameData gameData = connect(auth, gameID);
        String username = authService.username(auth);
        ChessGame game = gameData.game();
        boolean isWhite = username.equals(gameData.whiteUsername());
        boolean isBlack = username.equals(gameData.blackUsername());
        if (!(isWhite || isBlack)) {
            throw new Exception("Error: Resigning as observer");
        }
        if (game.isGameOver()) {
            throw new Exception("Error: Resigning after game ended");
        }
        game.setGameOver(true);
        gameDao.updateGame(gameData.gameID(),gameData.whiteUsername(),gameData.blackUsername(),gameData.gameName(),game);
        return gameData;
    }

    public GameData leave(String auth, int gameID) throws Exception {
        GameData gameData = connect(auth, gameID);
        String username = authService.username(auth);
        String whiteUsername = gameData.whiteUsername();
        String blackUsername = gameData.blackUsername();
        if (username.equals(whiteUsername)) {
            whiteUsername = null;
        }
        if (username.equals(blackUsername)) {
            blackUsername = null;
        }
        if (whiteUsername!=gameData.whiteUsername() || blackUsername!=gameData.blackUsername()) {
            gameDao.updateGame(gameData.gameID(),whiteUsername,blackUsername,gameData.gameName(),gameData.game());
        }
        return new GameData(gameID,whiteUsername,blackUsername,gameData.gameName(),gameData.game());
    }
}
