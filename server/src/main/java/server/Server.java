package server;

import com.google.gson.Gson;
import dataaccess.*;
import dataaccess.sql.DatabaseSetup;
import dataaccess.sql.*;
import io.javalin.*;
import service.*;

import io.javalin.http.Context;
import websocket.ConnectionManager;
import websocket.WebSocketHandler;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;

import java.util.Map;

public class Server {
    private final UserDAO userDAO = new SqlUserDAO();
    private final AuthDAO authDAO = new SqlAuthDAO();
    private final GameDAO gameDAO = new SqlGameDAO();

    private final ClearService clearService = new ClearService(userDAO, authDAO, gameDAO);
    private final UserService userService = new UserService(userDAO, authDAO);
    private final GameService gameService = new GameService(gameDAO, authDAO);

    private final Javalin javalin;

    public Server() {
        try {
            DatabaseSetup.createTables();
        } catch (DataAccessException ex) {
            throw new RuntimeException(ex);
        }
        javalin = Javalin.create(config -> config.staticFiles.add("web"));

        javalin.put("/game", ctx -> {
            String authToken = ctx.header("authorization");
            JoinGameRequest request = new Gson().fromJson(ctx.body(), JoinGameRequest.class);
            gameService.joinGame(authToken, request);
            ctx.result("{}");
        });

        javalin.get("/game", ctx -> {
            String authToken = ctx.header("authorization");
            ListGamesResult result = gameService.listGames(authToken);
            ctx.result(new Gson().toJson(result));
        });

        javalin.post("/game", ctx -> {
            String authToken = ctx.header("authorization");
            CreateGameRequest request = new Gson().fromJson(ctx.body(), CreateGameRequest.class);
            CreateGameResult result = gameService.createGame(authToken, request);
            ctx.result(new Gson().toJson(result));
        });

        javalin.delete("/session", ctx -> {
            String authToken = ctx.header("authorization");
            userService.logout(authToken);
            ctx.result("{}");
        });

        javalin.post("/session", ctx -> {
            LoginRequest request = new Gson().fromJson(ctx.body(), LoginRequest.class);
            LoginResult result = userService.login(request);
            ctx.result(new Gson().toJson(result));
        });

        javalin.post("/user", ctx -> {
            RegisterRequest request = new Gson().fromJson(ctx.body(), RegisterRequest.class);
            RegisterResult result = userService.register(request);
            ctx.result(new Gson().toJson(result));
        });

        javalin.delete("/db", ctx -> {
            clearService.clear();
            ctx.result("{}");
        });

        ConnectionManager manager = new ConnectionManager();
        WebSocketHandler handler = new WebSocketHandler(userService, gameService, manager);
        javalin.ws("/ws", ws -> {
            ws.onConnect(ctx -> ctx.enableAutomaticPings());
            ws.onMessage(ctx -> {
                String clientText = ctx.message();
                UserGameCommand command = new Gson().fromJson(clientText, UserGameCommand.class);
                try {
                    switch (command.getCommandType()) {
                        case CONNECT -> handler.connect(command, ctx.session);
                        case MAKE_MOVE -> handler.move(new Gson().fromJson(ctx.message(), MakeMoveCommand.class), ctx.session);
                        case RESIGN -> handler.resign(new Gson().fromJson(ctx.message(), UserGameCommand.class), ctx.session);
                        case LEAVE -> handler.leave(new Gson().fromJson(ctx.message(), UserGameCommand.class), ctx.session);
                    }
                } catch (Exception e) {
                    manager.messageOne(ctx.session, ServerMessage.error(e.getMessage()));
                }

            });
            ws.onClose(ctx -> {});
        });

        javalin.exception(BadRequestException.class, (e, ctx) -> sendError(ctx, 400, e.getMessage()));
        javalin.exception(UnauthorizedException.class, (e, ctx) -> sendError(ctx, 401, e.getMessage()));
        javalin.exception(AlreadyTakenException.class, (e, ctx) -> sendError(ctx, 403, e.getMessage()));
        javalin.exception(DataAccessException.class, (e, ctx) -> sendError(ctx, 500, "Error: " + e.getMessage()));
    }

    public int run(int desiredPort) {
        javalin.start(desiredPort);
        return javalin.port();
    }

    public void stop() {
        javalin.stop();
    }

    private void sendError(Context ctx, int status, String message) {
        ctx.status(status);
        ctx.result(new Gson().toJson(Map.of("message", message)));
    }
}
