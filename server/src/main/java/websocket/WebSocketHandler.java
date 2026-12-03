package websocket;

import chess.ChessGame;
import chess.ChessPosition;
import chess.InvalidMoveException;
import com.google.gson.Gson;
import dataaccess.DataAccessException;
import model.AuthData;
import model.GameData;
import org.eclipse.jetty.websocket.api.Session;
import service.BadRequestException;
import service.GameService;
import service.UnauthorizedException;
import service.UserService;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;

import java.io.IOException;

public class WebSocketHandler {
    private final UserService userService;
    private final GameService gameService;
    private final ConnectionManager connectionManager;

    public WebSocketHandler(UserService userService, GameService gameService, ConnectionManager connectionManager) {
        this.userService = userService;
        this.gameService = gameService;
        this.connectionManager = connectionManager;
    }

    public void handleMessage(String message, Session session) throws IOException {
        try {
            UserGameCommand command = new Gson().fromJson(message, UserGameCommand.class);
            switch (command.getCommandType()) {
                case CONNECT -> connect(command, session);
                case MAKE_MOVE -> move(new Gson().fromJson(message, MakeMoveCommand.class), session);
                case RESIGN -> resign(command, session);
                case LEAVE -> leave(command, session);
            }
        } catch (Exception e) {
            connectionManager.messageOne(session, ServerMessage.error(e.getMessage()));
        }
    }

    public void connect(UserGameCommand command, Session session)
            throws UnauthorizedException, DataAccessException, BadRequestException, IOException {
        AuthData authData = userService.checkAuth(command.getAuthToken());
        GameData gameData = gameService.checkGame(command.getGameID());
        connectionManager.add(command.getGameID(), session);

        connectionManager.messageOne(session, ServerMessage.loadGame(gameData.game()));
        String message;
        if (authData.username().equals(gameData.whiteUsername())) {
            message = authData.username() + " joined as white";
        } else if (authData.username().equals(gameData.blackUsername())) {
            message = authData.username() + " joined as black";
        } else {
            message = authData.username() + " is observing";
        }
        connectionManager.messageAllButOne(command.getGameID(), session, ServerMessage.notification(message));
    }

    public void move(MakeMoveCommand command, Session session) throws UnauthorizedException, DataAccessException, BadRequestException, IOException {
        AuthData authData = userService.checkAuth(command.getAuthToken());
        GameData gameData = gameService.checkGame(command.getGameID());
        ChessGame.TeamColor color;
        if (authData.username().equals(gameData.whiteUsername())) {
            color = ChessGame.TeamColor.WHITE;
        } else if (authData.username().equals(gameData.blackUsername())) {
            color = ChessGame.TeamColor.BLACK;
        } else {
            throw new BadRequestException("Error: observers cannot make moves");
        }

        if (gameData.game().isGameOver()) {
            throw new BadRequestException("Error: the game has ended");
        }

        ChessGame.TeamColor currentColor = gameData.game().getTeamTurn();
        if (!currentColor.equals(color)) {
            throw new BadRequestException("Error: wait for your turn");
        }

        try {
            gameData.game().makeMove(command.getMove());
        } catch (InvalidMoveException e) {
            throw new BadRequestException("Error: illegal move");
        }

        ChessGame.TeamColor opponentColor = gameData.game().getTeamTurn();
        String opponentName;
        if (opponentColor == ChessGame.TeamColor.WHITE) {
            opponentName = gameData.whiteUsername();
        } else {
            opponentName = gameData.blackUsername();
        }

        String finalMessage = null;
        if (gameData.game().isInCheckmate(opponentColor)) {
            gameData.game().setGameOver(true);
            finalMessage = opponentName + " is in checkmate. The game is over and " + authData.username() + " wins!";
        } else if (gameData.game().isInStalemate(opponentColor)) {
            gameData.game().setGameOver(true);
            finalMessage = "The game is over. It's a draw!";
        } else if (gameData.game().isInCheck(opponentColor)) {
            finalMessage = opponentName + " is in check!";
        }

        gameService.saveGame(gameData);
        connectionManager.messageAll(gameData.gameID(), ServerMessage.loadGame(gameData.game()));

        String message = authData.username() +
                " moved from " +
                convertPosition(command.getMove().getStartPosition()) +
                " to " +
                convertPosition(command.getMove().getEndPosition());
        connectionManager.messageAllButOne(gameData.gameID(), session, ServerMessage.notification(message));

        if (finalMessage != null) {
            connectionManager.messageAll(gameData.gameID(), ServerMessage.notification(finalMessage));
        }
    }

    public void resign(UserGameCommand command, Session session) throws UnauthorizedException, DataAccessException, BadRequestException {
        AuthData authData = userService.checkAuth(command.getAuthToken());
        GameData gameData = gameService.checkGame(command.getGameID());

        if (!authData.username().equals(gameData.whiteUsername()) && !authData.username().equals(gameData.blackUsername())) {
            throw new BadRequestException("Error: only active players can resign");
        }

        if (gameData.game().isGameOver()) {
            throw new BadRequestException("Error: the game is already over");
        }

        gameData.game().setGameOver(true);
        gameService.saveGame(gameData);
        connectionManager.messageAll(gameData.gameID(), ServerMessage.notification(authData.username() + " has resigned."));
    }

    public void leave(UserGameCommand command, Session session) throws UnauthorizedException, DataAccessException, BadRequestException {
        AuthData authData = userService.checkAuth(command.getAuthToken());
        GameData gameData = gameService.checkGame(command.getGameID());

        if (authData.username().equals(gameData.whiteUsername())) {
            GameData newGameData = new GameData(gameData.gameID(), null, gameData.blackUsername(), gameData.gameName(), gameData.game());
            gameService.saveGame(newGameData);
        } else if (authData.username().equals(gameData.blackUsername())) {
            GameData newGameData = new GameData(gameData.gameID(), gameData.whiteUsername(), null, gameData.gameName(), gameData.game());
            gameService.saveGame(newGameData);
        }

        connectionManager.remove(gameData.gameID(), session);
        connectionManager.messageAllButOne(gameData.gameID(), session, ServerMessage.notification(authData.username() + " has left the game."));
    }

    private String convertPosition(ChessPosition position) {
        char letter = (char) ('a' + (position.getColumn() - 1));
        String row = String.valueOf(position.getRow());
        return letter + row;
    }
}
