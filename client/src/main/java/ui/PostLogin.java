package ui;

import chess.ChessBoard;
import client.GameSummary;
import client.ResponseException;
import client.ServerFacade;

import java.util.ArrayList;
import java.util.List;

public class PostLogin implements InputHandler {
    private final ServerFacade facade;
    private final String authToken;
    private List<GameSummary> games = new ArrayList<>();
    private final BoardDrawing drawing = new BoardDrawing();
    private int gameID;
    private boolean whiteView;

    public PostLogin(ServerFacade facade, String authToken) {
        this.facade = facade;
        this.authToken = authToken;
    }

    private ResultType play(String[] words) {
        if (words.length != 3) {
            return new ResultType("Usage: play <game number> <white|black>");
        }
        int gameNumber;
        try {
            gameNumber = Integer.parseInt(words[1]);
        } catch (NumberFormatException e) {
            return new ResultType("Game number must be an integer");
        }
        if (games.isEmpty()) {
            return new ResultType("Run list first to see the available games");
        }
        if (gameNumber > games.size() || gameNumber < 1) {
            return new ResultType("Pick a game number from the list");
        }
        String color = words[2].toLowerCase();
        if (!color.equals("black") && !color.equals("white")) {
            return new ResultType("Color must be white or black");
        }
        try {
            GameSummary game = games.get(gameNumber - 1);
            facade.joinGame(authToken, color.toUpperCase(), game.gameID());
            gameID = game.gameID();
            whiteView = color.equals("white");
            return new ResultType("Joined game: " + game.gameName(), Destination.GAMEPLAY);
        } catch (ResponseException e) {
            if (e.getStatusCode() == 403) {
                return new ResultType("Unable to join game: that color is taken, please try again");
            } else if (e.getStatusCode() == 401) {
                return new ResultType("Invalid session: please log out and log in again");
            } else {
                return new ResultType("Unable to join game: " + e.getMessage());
            }
        }
    }

    private ResultType observe(String[] words) {
        if (words.length != 2) {
            return new ResultType("Usage: observe <game number>");
        }
        int gameNumber;
        try {
            gameNumber = Integer.parseInt(words[1]);
        } catch (NumberFormatException e) {
            return new ResultType("Game number must be an integer");
        }
        if (games.isEmpty()) {
            return new ResultType("Run list first to see the available games");
        }
        if (gameNumber > games.size() || gameNumber < 1) {
            return new ResultType("Pick a game number from the list");
        }
        GameSummary game = games.get(gameNumber - 1);
        ChessBoard board = new ChessBoard();
        board.resetBoard();
        return new ResultType("Observing: " + game.gameName() + "\n" + drawing.drawBoard(board, true));
    }

    @Override
    public ResultType eval(String input) {
        String[] words = input.trim().split("\\s+");
        if (words.length == 0) {
            return new ResultType("Type help to see commands");
        }
        String command = words[0].toLowerCase();

        if (command.equals("help")) {
            String menu = """
                    help - to list all commands
                    logout - to simply logout
                    create <name> - to create a game
                    list - to list the games
                    play <game number> <white|black> - to play a game
                    observe <game number> - to spectate a chosen game""";
            return new ResultType(menu);
        } else if (command.equals("logout")) {
            if (words.length != 1) {
                return new ResultType("Usage: logout");
            }
            try {
                facade.logout(authToken);
                return new ResultType("Logged out: Thanks for playing!", Destination.PRELOGIN);
            } catch (ResponseException e) {
                if (e.getStatusCode() == 401) {
                    return new ResultType("Invalid session: please log out and log in again");
                }
                return new ResultType("Logged out: Thanks for playing!", Destination.PRELOGIN);
            }
        } else if (command.equals("create")) {
            if (words.length != 2) {
                return new ResultType("Usage: create <name>");
            }
            try {
                facade.createGame(authToken, words[1]);
                return new ResultType("Created game: " + words[1]);
            } catch (ResponseException e) {
                if (e.getStatusCode() == 401) {
                    return new ResultType("Invalid session: please log out and log in again");
                }
                return new ResultType("Could not create game: " + e.getMessage());
            }
        } else if (command.equals("list")) {
            if (words.length != 1) {
                return new ResultType("Usage: list");
            }
            try {
                games = facade.listGames(authToken);
                if (games.isEmpty()) {
                    return new ResultType("No games yet");
                }
                int index = 0;
                StringBuilder text = new StringBuilder();
                for (GameSummary game : games) {
                    int gameNumber = index + 1;
                    text.append(gameNumber).append(". ")
                            .append(game.gameName()).append(" ")
                            .append("white: ")
                            .append(userText(game.whiteUsername())).append(", ")
                            .append("black: ")
                            .append(userText(game.blackUsername())).append("\n");
                    index++;
                }
                String result = text.toString();
                return new ResultType(result);
            } catch (ResponseException e) {
                if (e.getStatusCode() == 401) {
                    return new ResultType("Invalid session: please log out and log in again");
                }
                return new ResultType("Could not list games: " + e.getMessage());
            }
        } else if (command.equals("play")) {
            return play(words);
        } else if (command.equals("observe")) {
            return observe(words);
        }
        return new ResultType("Unknown command, type 'help'");
    }

    private String userText(String user) {
        return (user == null) ? "open" : user;
    }

    public int getGameID() {return gameID;}
    public boolean isWhiteView() {return whiteView;}
}