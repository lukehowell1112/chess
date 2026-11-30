package ui;

import chess.ChessGame;
import client.ResponseException;
import websocket.ServerMessageHandler;
import websocket.WebSocketFacade;
import websocket.messages.ServerMessage;

public class Gameplay implements InputHandler, ServerMessageHandler {

    private final WebSocketFacade webSocket;
    private ChessGame game;
    private final String authToken;
    private final int gameID;
    private final boolean whiteView;

    public Gameplay(String authToken, int gameID, boolean whiteView, String url) throws ResponseException {
        this.authToken = authToken;
        this.gameID = gameID;
        this.whiteView = whiteView;
        this.webSocket = new WebSocketFacade(url, this);
        webSocket.connect(authToken, gameID);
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
                    redraw - to redraw the board
                    leave - to leave the game
                    move <from> <to> [promotion] - to move a desired piece
                    resign - to resign
                    highlight <square> - to highlight valid moves""";
            return new ResultType(menu);
        } else if (command.equals("redraw")) {
            return new ResultType(BoardDrawing.drawBoard(game.getBoard(), whiteView));
        } else if (command.equals("leave")) {
            
        } else if (command.equals("move")) {

        } else if (command.equals("resign")) {

        } else if (command.equals("highlight")) {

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
