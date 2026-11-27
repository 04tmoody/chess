package service;

import model.GameData;
import model.request.CreateGameRequest;
import model.request.JoinGameRequest;
import model.request.LoginRequest;
import model.request.RegisterRequest;
import model.result.ListGamesResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import chess.*;

import static org.junit.jupiter.api.Assertions.*;

public class GameServiceTests {
    private GameService service;
    private String auth;
    private String blackAuth;
    private String observerAuth;

    @BeforeEach
    void setup() {
        AuthService authService = new AuthService();
        UserService userService = new UserService(authService);
        service = new GameService(authService);

        assertDoesNotThrow(authService::clear);
        assertDoesNotThrow(userService::clear);
        assertDoesNotThrow(service::clear);

        auth = assertDoesNotThrow(() -> userService.register(
                new RegisterRequest("Test User", "Password", "email@email.com")).authToken()
        );

        blackAuth = assertDoesNotThrow(() -> userService.register(
                new RegisterRequest("Black Player", "Password", "black@email.com")).authToken()
        );

        observerAuth = assertDoesNotThrow(() -> userService.register(
                new RegisterRequest("Observer", "Password", "observer@email.com")).authToken()
        );
    }

    private int setupGame() {
        int gameID = assertDoesNotThrow(() -> service.createGame(new CreateGameRequest("Test Game"), auth)).gameID();
        assertDoesNotThrow(() -> service.joinGame(new JoinGameRequest("WHITE", gameID), auth));
        assertDoesNotThrow(() -> service.joinGame(new JoinGameRequest("BLACK", gameID), blackAuth));
        return gameID;
    }

    private GameData move(String auth, int gameID, int startRow, int startCol, int endRow, int endCol) {
        ChessMove move = new ChessMove(
                new ChessPosition(startRow, startCol),
                new ChessPosition(endRow, endCol),
                null
        );
        return assertDoesNotThrow(() -> service.makeMove(auth, gameID, move));
    }

    @Test
    @DisplayName("Create Game - Positive Case")
    void createGameSuccess() {
        CreateGameRequest req = new CreateGameRequest("Legendary Battle");
        assertDoesNotThrow(() -> service.createGame(req,auth));
    }

    @Test
    @DisplayName("Create Game - Negative Case (null gameName)")
    void createGameNull() {
        CreateGameRequest req = new CreateGameRequest(null);
        assertThrows(Exception.class, () -> service.createGame(req,auth));
    }

    @Test
    @DisplayName("Create Game - Negative Case (unauthorized)")
    void createGameUnauthorized() {
        CreateGameRequest req = new CreateGameRequest("Gary's Game");
        assertThrows(UnauthorizedException.class, () -> service.createGame(req,"fake"));
    }

    @Test
    @DisplayName("List Games - Positive Case")
    void listGamesSuccess() {
        CreateGameRequest req = new CreateGameRequest("Gary's Game");
        assertDoesNotThrow(() -> service.createGame(req,auth));

        CreateGameRequest req2 = new CreateGameRequest("Bob's Game");
        assertDoesNotThrow(() -> service.createGame(req2,auth));

        CreateGameRequest req3 = new CreateGameRequest("Steve's Game");
        assertDoesNotThrow(() -> service.createGame(req3,auth));

        ListGamesResult result = assertDoesNotThrow(() -> service.listGames(auth));
        assertEquals(3,result.games().size());
        assertEquals("Gary's Game",result.games().get(0).gameName());
        assertEquals("Bob's Game",result.games().get(1).gameName());
        assertEquals("Steve's Game",result.games().get(2).gameName());
    }

    @Test
    @DisplayName("List Games - Negative Case (Unauthorized)")
    void listGamesUnauthorized() {
        assertThrows(UnauthorizedException.class, () -> service.listGames("hacker"));
    }

    @Test
    @DisplayName("Join Game - Positive Case")
    void joinGameSuccess() {
        CreateGameRequest req = new CreateGameRequest("Gary's Game");
        int gameID = assertDoesNotThrow(() -> service.createGame(req,auth)).gameID();
        JoinGameRequest req2 = new JoinGameRequest("WHITE",gameID);
        assertDoesNotThrow(() -> service.joinGame(req2,auth));
        JoinGameRequest req3 = new JoinGameRequest("BLACK",gameID);
        assertDoesNotThrow(() -> service.joinGame(req3,auth));
    }

    @Test
    @DisplayName("Join Game - Negative Case (invalid gameID)")
    void joinGameBadID() {
        JoinGameRequest req = new JoinGameRequest("WHITE",-1);
        assertThrows(Exception.class, () -> service.joinGame(req,auth));
    }

    @Test
    @DisplayName("Join Game - Negative Case (Unauthorized)")
    void joinGameUnauthorized() {
        CreateGameRequest req = new CreateGameRequest("Gary's Game");
        int gameID = assertDoesNotThrow(() -> service.createGame(req,auth)).gameID();
        JoinGameRequest req2 = new JoinGameRequest("WHITE",gameID);
        assertThrows(UnauthorizedException.class, () -> service.joinGame(req2,"hehehe"));
    }

    @Test
    @DisplayName("Join Game - Negative Case (Game Already Taken)")
    void joinGameDuplicate() {
        CreateGameRequest req = new CreateGameRequest("Gary's Game");
        int gameID = assertDoesNotThrow(() -> service.createGame(req,auth)).gameID();
        JoinGameRequest req2 = new JoinGameRequest("WHITE",gameID);
        assertDoesNotThrow(() -> service.joinGame(req2,auth));
        JoinGameRequest req3 = new JoinGameRequest("WHITE",gameID);
        assertThrows(AlreadyTakenException.class, () -> service.joinGame(req3,auth));
    }

    @Test
    @DisplayName("Connect - Positive Case (Player)")
    void connectPlayerSuccess() {
        int gameID = setupGame();
        GameData result = assertDoesNotThrow(() -> service.connect(auth, gameID));
        assertEquals(gameID, result.gameID());
        assertEquals("Test User", result.whiteUsername());
        assertEquals("Black Player", result.blackUsername());
        assertNotNull(result.game());
    }

    @Test
    @DisplayName("Connect - Positive Case (Observer)")
    void connectObserverSuccess() {
        int gameID = setupGame();
        GameData result = assertDoesNotThrow(() -> service.connect(observerAuth, gameID));
        assertEquals(gameID, result.gameID());
        assertEquals("Test User", result.whiteUsername());
        assertEquals("Black Player", result.blackUsername());
    }

    @Test
    @DisplayName("Connect - Negative Case (Unauthorized)")
    void connectUnauthorized() {
        int gameID = setupGame();
        assertThrows(UnauthorizedException.class, () -> service.connect("fake", gameID));
    }

    @Test
    @DisplayName("Connect - Negative Case (Invalid Game ID)")
    void connectBadID() {
        assertThrows(Exception.class, () -> service.connect(auth, -1));
    }

    @Test
    @DisplayName("Make Move - Positive Case")
    void makeMoveSuccess() {
        int gameID = setupGame();
        ChessPosition start = new ChessPosition(2, 5);
        ChessPosition end = new ChessPosition(4, 5);
        ChessMove move = new ChessMove(start, end, null);

        GameData result = assertDoesNotThrow(() -> service.makeMove(auth, gameID, move));

        assertNull(result.game().getBoard().getPiece(start));
        ChessPiece newPiece = new ChessPiece(ChessGame.TeamColor.WHITE, ChessPiece.PieceType.PAWN);
        assertEquals(newPiece, result.game().getBoard().getPiece(end));
        assertEquals(ChessGame.TeamColor.BLACK, result.game().getTeamTurn());

        GameData saved = assertDoesNotThrow(() -> service.connect(auth, gameID));
        assertEquals(result.game().getBoard(), saved.game().getBoard());
        assertEquals(ChessGame.TeamColor.BLACK, saved.game().getTeamTurn());
    }

    @Test
    @DisplayName("Make Move - Positive Case (Checkmate)")
    void makeMoveCheckmate() {
        int gameID = setupGame();

        move(auth, gameID, 2, 6, 3, 6);      // f3
        move(blackAuth, gameID, 7, 5, 5, 5); // e5
        move(auth, gameID, 2, 7, 4, 7);      // g4
        GameData result = move(blackAuth, gameID, 8, 4, 4, 8); // Qh4#

        assertTrue(result.game().isInCheckmate(ChessGame.TeamColor.WHITE));
        assertTrue(result.game().isGameOver());

        GameData saved = assertDoesNotThrow(() -> service.connect(auth, gameID));

        assertTrue(saved.game().isGameOver());
    }

    @Test
    @DisplayName("Resign - Positive Case")
    void resignSuccess() {
        int gameID = setupGame();
        GameData result = assertDoesNotThrow(() -> service.resign(auth, gameID));
        assertTrue(result.game().isGameOver());
        assertEquals("Test User", result.whiteUsername());
        assertEquals("Black Player", result.blackUsername());
    }

    @Test
    @DisplayName("Resign - Positive Case (Out of Turn)")
    void resignOutOfTurn() {
        int gameID = setupGame();
        GameData result = assertDoesNotThrow(() -> service.resign(blackAuth, gameID));
        assertTrue(result.game().isGameOver());
        assertEquals(ChessGame.TeamColor.WHITE, result.game().getTeamTurn());
    }

    @Test
    @DisplayName("Resign - Negative Case (Observer)")
    void resignObserver() {
        int gameID = setupGame();
        assertThrows(Exception.class, () -> service.resign(observerAuth, gameID));
        GameData saved = assertDoesNotThrow(() -> service.connect(auth, gameID));
        assertFalse(saved.game().isGameOver());
    }

    @Test
    @DisplayName("Resign - Negative Case (Game Over)")
    void resignGameOver() {
        int gameID = setupGame();
        assertDoesNotThrow(() -> service.resign(auth, gameID));
        assertThrows(Exception.class, () -> service.resign(blackAuth, gameID));
    }
}