package client;

import chess.*;

import java.util.*;

import model.AuthData;
import model.GameData;
import ui.ChessDisplay;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import static ui.EscapeSequences.*;

public class ChessClient implements ServerMessageObserver {

    private final ServerFacade server;
    private boolean loggedIn = false;
    private boolean inGame = false;
    private String auth = null;
    private String user = null;
    private boolean finished;
    private final ChessDisplay display;
    private volatile ChessGame currentGame = null;
    private Integer currentGameID = null;
    private ChessGame.TeamColor userColor = null;

    public ChessClient(String serverUrl) {
        server = new ServerFacade(serverUrl,this);
        display = new ChessDisplay();
    }

    public void run() {
        finished = false;
        System.out.println("Welcome to Chess240!");
        try (Scanner scanner = new Scanner(System.in)) {
            while (!finished) {
                System.out.print((loggedIn ? "["+user+"]" : "[Unknown User]")+" >>> ");
                String command = scanner.nextLine().toLowerCase(Locale.ROOT);
                if (inGame) {
                    inGameCommand(scanner,command);
                } else if (loggedIn) {
                    postLoginCommand(scanner, command);
                } else {
                    preLoginCommand(scanner, command);
                }
                System.out.println();
            }
        }
    }

    private void preLoginCommand(Scanner scanner, String command) {
        switch (command) {
            case "quit" -> {
                System.out.println("Thanks for playing chess. Goodbye!");
                finished = true;
            }
            case "help" -> preLoginHelp();
            case "login" -> login(scanner);
            case "register" -> register(scanner);
            case "logout", "create game", "list games", "play game", "observe game", "settings" ->
                    System.out.println("You must login first before you can use that command. Type 'login' to do so!");
            default -> System.out.println("Sorry! I didn't understand that. Type 'help' for a list of options.");
        }
    }

    private void postLoginCommand(Scanner scanner, String command) {
        switch (command) {
            case "help" -> postLoginHelp();
            case "logout" -> logout();
            case "create game" -> createGame(scanner);
            case "list games" -> listGames();
            case "play game" -> playGame(scanner);
            case "observe game" -> observeGame(scanner);
            case "settings" -> changeSettings(scanner);
            case "quit", "login", "register" ->
                System.out.println("You must logout first before you can use that command. Type 'logout' to do so!");
            default -> System.out.println("Sorry! I didn't understand that. Type 'help' for a list of options.");
        }
    }

    private void inGameCommand(Scanner scanner, String command) {
        command = (command+" -").trim().split(" ", 2)[0]; // Get First Word
        switch (command) {
            case "help" -> inGameHelp();
            case "redraw", "board" -> redrawBoard();
            case "leave" -> leave();
            case "make", "move" -> makeMove(scanner);
            case "resign" -> resign(scanner);
            case "highlight", "legal", "moves" -> highlightLegalMoves(scanner);
            case "settings" -> changeSettings(scanner);
            case "logout", "create", "list", "play", "observe", "quit", "login", "register" ->
                    System.out.println("You must leave the game before you can use that command. Type 'leave' to do so!");
            default -> System.out.println("Sorry! I didn't understand that. Type 'help' for a list of options.");
        }
    }

    private void preLoginHelp() {
        System.out.println("To get started, type one of the following commands:\n"+
                "\t'help' - print out these instructions\n"+
                "\t'quit' - end the program ):\n"+
                "\t'login' - login to your Chess240 account\n" +
                "\t'register' - create an account if you don't have one yet");
    }

    private void postLoginHelp() {
        System.out.println("To get started, type one of the following commands:\n"+
                "\t'help' - print out these instructions\n"+
                "\t'logout' - log out of your account\n"+
                "\t'create game' - create a new chess game\n" +
                "\t'list games' - get a list of games you can observe or join\n" +
                "\t'play game' - join a game of chess as a player\n"+
                "\t'observe game' - observe a game of chess\n"+
                "\t'settings' - change the board's color scheme");
    }

    private void inGameHelp() {
        System.out.println("To get started playing the game, type one of the following commands:\n"+
                "\t'help' - print out these instructions\n"+
                "\t'redraw chess board' - show the current board state\n"+
                "\t'leave' - leave the current game you're playing\n" +
                "\t'make move' - if it's your turn, move one of your pieces\n" +
                "\t'resign' - forfeit and end the game\n"+
                "\t'highlight legal moves' - show what moves a piece can make\n"+
                "\t'settings' - change the board's color scheme");
    }

    private void login(Scanner scanner) {
        System.out.println("Enter your account information");
        System.out.print("Username: ");
        String username = scanner.nextLine();
        System.out.print("Password: ");
        String password = scanner.nextLine();
        try {
            AuthData response = server.login(username,password);
            auth = response.authToken();
            user = response.username();
            loggedIn = true;
            System.out.println("Welcome "+username+"!");
        } catch (Exception ex) {
            if (ex.getMessage()!=null && ex.getMessage().contains("unauthorized")) {
                System.out.println("That password is incorrect or that username doesn't exist. Type 'login' to try again!");
            } else {
                System.out.println("Hmmm... something went wrong logging in. Try again later!");
            }
        }
    }

    private void register(Scanner scanner) {
        System.out.println("Let's set up your account!");
        System.out.print("Username: ");
        String username = scanner.nextLine();
        System.out.print("Password: ");
        String password = scanner.nextLine();
        System.out.print("Email: ");
        String email = scanner.nextLine();
        try {
            AuthData response = server.register(username,password,email);
            auth = response.authToken();
            user = response.username();
            loggedIn = true;
            System.out.println("Account Registered! Welcome "+username);
        } catch (Exception ex) {
            if (ex.getMessage()!=null && ex.getMessage().contains("already taken")) {
                System.out.println("That username is already taken! Type 'register' to try again.");
            } else {
                System.out.println("Hmmm... something went wrong registering. Try again later!");
            }
        }
    }

    private void logout() {
        try {
            server.logout(auth);
            System.out.println("You have successfully logged out!");
            loggedIn = false;
            user = null;
            auth = null;
        } catch (Exception ex) {
            System.out.println("Something went wrong logging out! Try again later.");
        }
    }

    private void createGame(Scanner scanner) {
        System.out.println("Let's create a new game! What do you want to call it?");
        System.out.print("Game Name: ");
        String name = scanner.nextLine();
        try {
            server.createGame(name,auth);
            System.out.println("New game '" + name + "' created successfully.");
        } catch (Exception ex) {
            System.out.println("Something went wrong creating your game! Try again later.");
        }
    }

    private void listGames() {
        try {
            List<GameData> games = server.listGames(auth);
            if (games.isEmpty()) {
                System.out.println("No games yet... type 'create game' to make one.");
            }
            System.out.println("Here are all current chess games:");
            int i = 0;
            for (GameData game: games) {
                i+=1;
                System.out.printf("\t[%d] %s\n",i,game.gameName());
                String white = game.whiteUsername();
                String black = game.blackUsername();
                System.out.print(SET_TEXT_COLOR_LIGHT_GREY);
                if (white==null && black==null) {
                    System.out.println("\t ┕ (no players joined)");
                } else {
                    if (white==null) {
                        white = "(not joined)";
                    }
                    if (black==null) {
                        black = "(not joined)";
                    }
                    System.out.printf("\t ┣ White Player: %s\n",white);
                    System.out.printf("\t ┕ Black Player: %s\n",black);
                }
                System.out.print(RESET_TEXT_COLOR);
            }
        } catch (Exception ex) {
            System.out.println("Something went wrong finding the chess games. Try again later.");
        }
    }

    private void playGame(Scanner scanner) {
        try {
            List<GameData> games = server.listGames(auth);
            System.out.println("Which game would you like to join? (Use 'list games' to see all game options)");
            System.out.print("Game #: ");
            String gameInput = scanner.nextLine();
            try {
                int game = Integer.parseInt(gameInput);
                if (game>games.size() || game<1) {
                    throw new Exception();
                }
                int gameID = games.get(game-1).gameID();
                boolean whiteTaken = games.get(game-1).whiteUsername()!=null;
                boolean blackTaken = games.get(game-1).blackUsername()!=null;
                String color = null;
                if (whiteTaken && blackTaken) {
                    System.out.println("Game #"+gameInput+" is full. Try a different game.");
                    return;
                } else if (!whiteTaken && !blackTaken) {
                    System.out.print("Enter your color (White/Black): ");
                    char colorChar = (scanner.nextLine()+" ").toLowerCase(Locale.ROOT).charAt(0);
                    if (colorChar=='w') {
                        color = "WHITE";
                    }
                    else if (colorChar=='b') {
                        color = "BLACK";
                    }
                    else {
                        System.out.println("Unknown color. Failed to join game.");
                        return;
                    }
                } else {
                    color = blackTaken ? "WHITE" : "BLACK";
                }
                currentGameID = gameID;
                userColor = color.equals("WHITE") ? ChessGame.TeamColor.WHITE : ChessGame.TeamColor.BLACK;
                inGame = true;
                server.joinGame(gameID,color,auth);
                System.out.println("Joined Game '"+games.get(game-1).gameName()+
                        "' as "+color.toUpperCase(Locale.ROOT)+"!");
            } catch (Exception ex) {
                resetGameState();
                System.out.printf("Game #%s could not be found. Try a number from 1-%d\n",gameInput,games.size());
            }
        } catch (Exception ex) {
            System.out.println("Hmmm... Something went wrong finding games to play. Try again later.");
        }
    }

    private void observeGame(Scanner scanner) {
        try {
            List<GameData> games = server.listGames(auth);
            System.out.println("Which game would you like to join? (Use 'list games' to see all game options)");
            System.out.print("Game #: ");
            String gameInput = scanner.nextLine();
            try {
                int game = Integer.parseInt(gameInput);
                if (game>games.size() || game<1) {
                    throw new Exception();
                }
                int gameID = games.get(game-1).gameID();
                currentGameID = gameID;
                userColor = null;
                inGame = true;
                server.joinGame(gameID,null,auth);
                System.out.println("Observing Game '"+games.get(game-1).gameName()+ "'!");
            } catch (Exception ex) {
                resetGameState();
                System.out.printf("Game #%s could not be found. Try a number from 1-%d\n",gameInput,games.size());
            }
        } catch (Exception ex) {
            System.out.println("Hmmm... Something went wrong finding games to play. Try again later.");
        }
    }

    private void resetGameState() {
        inGame = false;
        currentGame = null;
        currentGameID = null;
        userColor = null;
    }

    private void changeSettings(Scanner scanner) {
        System.out.println("Board Color Schemes:");
        System.out.println("  1. Sandcastle (Default)");
        System.out.println("  2. Coral");
        System.out.println("  3. Dusk");
        System.out.println("  4. Marine");
        System.out.println("  5. Wheat");
        System.out.print("Choose your color scheme (1-5): ");
        String scheme = scanner.nextLine();
        try {
            display.setColorScheme(Integer.parseInt(scheme));
            System.out.println("Switched to Color Scheme "+scheme+"!");
        } catch (Exception ex) {
            System.out.println("Hmmm... I don't know that color scheme. Sorry!");
        }
    }

    private void redrawBoard() {
        redrawBoard(List.of());
    }

    private void redrawBoard(Collection<ChessPosition> highlightedSpaces) {
        System.out.println();
        display.displayBoard(currentGame.getBoard(),userColor==ChessGame.TeamColor.BLACK,highlightedSpaces);
        System.out.println(SET_TEXT_COLOR_LIGHT_GREY + "\t\t" + currentGame.getTeamTurn() + " to move" + RESET_TEXT_COLOR);
        if (userColor!=null) {
            System.out.println(SET_TEXT_COLOR_LIGHT_GREY + "\t  Your Color: "+userColor+RESET_TEXT_COLOR);
        }
    }

    private void leave() {
        try {
            server.leave(auth, currentGameID);
            resetGameState();
            System.out.println("Leaving game!");
        } catch (Exception e) {
            System.out.println("Something went wrong trying to leave. Try again later!");
        }
    }

    private ChessPosition parsePosition(String input) throws Exception {
        input = input.trim().toLowerCase(Locale.ROOT);
        if (input.length() != 2) {
            throw new Exception("Invalid position");
        }
        int col = "abcdefgh".indexOf(input.charAt(0)) + 1;
        int row = "12345678".indexOf(input.charAt(1)) + 1;
        if (col == 0 || row == 0) {
            throw new Exception("Invalid position");
        }
        return new ChessPosition(row, col);
    }

    private ChessPiece.PieceType pieceInput(Scanner scanner) {
        String piece = " ";
        while (!"NBRQ".contains(piece.substring(0,1))) {
            System.out.print("Promote To (N/B/R/Q): ");
            piece = scanner.nextLine().toUpperCase(Locale.ROOT)+" ";
        }
        return switch (piece.substring(0,1)) {
            case "N" -> ChessPiece.PieceType.KNIGHT;
            case "B" -> ChessPiece.PieceType.BISHOP;
            case "R" -> ChessPiece.PieceType.ROOK;
            default -> ChessPiece.PieceType.QUEEN;
        };
    }

    private void makeMove(Scanner scanner) {
        if (userColor == null) {
            System.out.println("Observers cannot make moves!");
            return;
        }
        if (currentGame == null) {
            System.out.println("The game is still loading!");
            return;
        }
        System.out.println("What move would you like to make? (ex. a1 b2)");
        System.out.print("Enter Move: ");
        String moveInput = scanner.nextLine();
        try {
            String[] positions = moveInput.split(" ");
            if (positions.length!=2) {
                throw new Exception();
            }
            ChessPosition start = parsePosition(positions[0]);
            ChessPosition end = parsePosition(positions[1]);

            ChessPiece piece = currentGame.getBoard().getPiece(start);

            if (piece == null) {
                System.out.println("There is no piece at that position!");
                return;
            }

            ChessPiece.PieceType promotionPiece = null;
            if (piece.getPieceType()==ChessPiece.PieceType.PAWN && (end.getRow()==1 || end.getRow()==8)) {
                promotionPiece = pieceInput(scanner);
            }
            ChessMove move = new ChessMove(start,end,promotionPiece);
            try {
                server.makeMove(auth,currentGameID,move);
            } catch (Exception e) {
                System.out.println("Unable to send move. Try again later!");
            }
        } catch (Exception e) {
            System.out.println("Hmmm... I don't quite understand that move. Try a different one!");
        }
    }

    private void resign(Scanner scanner) {
        if (userColor==null) {
            System.out.println("Observers can't resign!");
            return;
        }
        System.out.print("Are you sure you want to resign (Y/N): ");
        boolean confirm = scanner.nextLine().trim().toLowerCase(Locale.ROOT).startsWith("y");
        if (!confirm) {
            return;
        }
        try {
            server.resign(auth,currentGameID);
        } catch (Exception e) {
            System.out.println("Something went wrong trying to resign...");
        }
    }

    private void highlightLegalMoves(Scanner scanner) {
        if (currentGame == null) {
            System.out.println("The game is still loading!");
            return;
        }
        System.out.println("What piece would you like to highlight moves for?");
        System.out.print("Enter the position of a piece: ");
        String space = scanner.nextLine();
        try {
            ChessPosition position = parsePosition(space);
            if (currentGame.getBoard().getPiece(position) == null) {
                System.out.println("There is no piece at that position!");
                return;
            }
            Collection<ChessMove> moves = currentGame.validMoves(position);
            HashSet<ChessPosition> highlightedSpaces = new HashSet<>();
            highlightedSpaces.add(position);
            for (ChessMove move : moves) {
                highlightedSpaces.add(move.getEndPosition());
            }
            redrawBoard(highlightedSpaces);
        } catch (Exception e) {
            System.out.println("I don't understand that position. Try something like 'a1' or 'g7'!");
        }
    }

    public void notify(ServerMessage message) {
        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                LoadGameMessage loadGame = (LoadGameMessage) message;
                currentGame = loadGame.getGame();
                redrawBoard();
            }
            case NOTIFICATION -> {
                NotificationMessage notification = (NotificationMessage) message;
                System.out.println("\n" + SET_TEXT_COLOR_BLUE + notification.getMessage() + RESET_TEXT_COLOR);
            }
            case ERROR -> {
                ErrorMessage errorMessage = (ErrorMessage) message;
                System.out.println();
                System.out.println(SET_TEXT_COLOR_RED + errorMessage.getErrorMessage() + RESET_TEXT_COLOR);
            }
        }
        System.out.print((loggedIn ? "[" + user + "]" : "[Unknown User]") + " >>> ");
    }
}
