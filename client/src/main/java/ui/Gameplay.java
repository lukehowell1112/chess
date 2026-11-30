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
        return null;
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
