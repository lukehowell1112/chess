package ui;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import client.ResponseException;
import websocket.ServerMessageHandler;
import websocket.WebSocketFacade;
import websocket.messages.ServerMessage;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

public class Gameplay implements InputHandler, ServerMessageHandler {

    private final WebSocketFacade webSocket;
    private ChessGame game;
    private final String authToken;
    private final int gameID;
    private final boolean whiteView;
    private boolean confirmResign = false;

    public Gameplay(String authToken, int gameID, boolean whiteView, String url) throws ResponseException {
        this.authToken = authToken;
        this.gameID = gameID;
        this.whiteView = whiteView;
        this.webSocket = new WebSocketFacade(url, this);
        webSocket.connect(authToken, gameID);
    }

    private static ChessPosition toPosition(String square) {
        if (square.length() != 2) {
            return null;
        }
        int col = square.charAt(0) - 'a' + 1;
        int row = square.charAt(1) - '0';
        if (row < 1 || row > 8 || col < 1 || col > 8) {
            return null;
        }
        return new ChessPosition(row, col);
    }

    private static ChessPiece.PieceType toPromotion(String piece) {
        return switch (piece.toLowerCase()) {
            case "queen" -> ChessPiece.PieceType.QUEEN;
            case "rook" -> ChessPiece.PieceType.ROOK;
            case "bishop" -> ChessPiece.PieceType.BISHOP;
            case "knight" -> ChessPiece.PieceType.KNIGHT;
            default -> null;
        };
    }

    @Override
    public ResultType eval(String input) {
        if (confirmResign) {
            confirmResign = false;
            if ("yes".equalsIgnoreCase(input.trim())) {
                try {
                    webSocket.resign(authToken, gameID);
                    return new ResultType("");
                } catch (ResponseException e) {
                    return new ResultType("Error: " + e.getMessage());
                }
            }
            return new ResultType("Resignation was canceled.");
        }
        String[] words = input.trim().split("\\s+");
        if (words.length == 0) {
            return new ResultType("Type help to see commands");
        }
        String command = words[0].toLowerCase();

        if (command.equals("help")) {
            String menu = """
                    help - to list all commands
                    redraw - to redraw the board
                    leave - to leave the game
                    move <from> <to> [promotion] - to move a desired piece
                    resign - to resign
                    highlight <square> - to highlight valid moves""";
            return new ResultType(menu);
        } else if (command.equals("redraw")) {
            return new ResultType(BoardDrawing.drawBoard(game.getBoard(), whiteView));
        } else if (command.equals("leave")) {
            if (words.length != 1) {
                return new ResultType("Usage: leave");
            }
            try {
                webSocket.leave(authToken, gameID);
                return new ResultType("You left the game", Destination.POSTLOGIN);
            } catch (ResponseException e) {
                return new ResultType("Error: " + e.getMessage());
            }
        } else if (command.equals("move")) {
            if (words.length != 3 && words.length != 4) {
                return new ResultType("Usage: move <from> <to> [promotion]");
            }

            ChessPosition start = toPosition(words[1].toLowerCase());
            ChessPosition end = toPosition(words[2].toLowerCase());
            if (start == null || end == null) {
                return new ResultType("Invalid square input. Example: move e7 e8 queen");
            }

            ChessPiece.PieceType promotion = null;
            if (words.length == 4) {
                promotion = toPromotion(words[3]);
                if (promotion == null) {
                    return new ResultType("Invalid promotion piece. Valid pieces: queen, rook, bishop, knight");
                }
            }

            ChessMove move = new ChessMove(start, end, promotion);
            try {
                webSocket.move(authToken, gameID, move);
                return new ResultType("");
            } catch (ResponseException e) {
                return new ResultType("Error: " + e.getMessage());
            }
        } else if (command.equals("resign")) {
            if (words.length != 1) {
                return new ResultType("Usage: resign");
            }
            confirmResign = true;
            return new ResultType("Are you sure you want to resign? Type yes or no.");

        } else if (command.equals("highlight")) {
            if (words.length != 2) {
                return new ResultType("Usage: highlight <square>");
            }
            ChessPosition position = toPosition(words[1].toLowerCase());
            if (position == null) {
                return new ResultType("Invalid square");
            }

            if (game.getBoard().getPiece(position) == null) {
                return new ResultType("There is no piece at that square");
            }

            Collection<ChessMove> possibleMoves = game.validMoves(position);
            Set<ChessPosition> positions = new HashSet<>();
            positions.add(position);

            for (ChessMove move : possibleMoves) {
                positions.add(move.getEndPosition());
            }

            return new ResultType(BoardDrawing.drawBoard(game.getBoard(), whiteView, positions));
        }

        return new ResultType("Unknown command, type 'help'");
    }

    @Override
    public void notify(ServerMessage message) {
        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                this.game = message.getGame();
                System.out.println();
                System.out.println(BoardDrawing.drawBoard(game.getBoard(), whiteView));
            }
            case NOTIFICATION -> System.out.println(message.getMessage());
            case ERROR -> System.out.println(message.getErrorMessage());
        }
    }
}
