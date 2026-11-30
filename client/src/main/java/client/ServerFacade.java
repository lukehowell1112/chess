package client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import model.AuthData;
import model.UserData;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

public class ServerFacade {
    private final String serverUrl;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final Gson gson = new Gson();

    public ServerFacade(int port) {
        serverUrl = "http://localhost:" + port;
    }

    public String getServerUrl() {
        return serverUrl;
    }

    private HttpRequest.BodyPublisher buildBody(Object body) {
        if (body == null) {
            return HttpRequest.BodyPublishers.noBody();
        }
        return HttpRequest.BodyPublishers.ofString(gson.toJson(body));
    }

    private String readErrorMessage(String body) {
        try {
            JsonObject json = gson.fromJson(body, JsonObject.class);
            return json.get("message").getAsString();
        } catch (RuntimeException ex) {
            return "Something went wrong";
        }
    }

    private <T> T makeRequest(String method, String path, Object body, String authToken,
                              Class<T> responseClass) throws ResponseException {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(serverUrl + path))
                .method(method, buildBody(body));
        if (body != null) {
            builder.header("Content-Type", "application/json");
        }
        if (authToken != null) {
            builder.header("authorization", authToken);
        }

        HttpResponse<String> response;
        try {
            response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException | InterruptedException ex) {
            throw new ResponseException(500, "Could not reach the server");
        }

        if (response.statusCode() != 200) {
            throw new ResponseException(response.statusCode(), readErrorMessage(response.body()));
        }
        if (responseClass == null) {
            return null;
        }
        return gson.fromJson(response.body(), responseClass);
    }

    private record LoginRequest(String username, String password) {}

    private record CreateGameRequest(String gameName) {}

    private record CreateGameReply(int gameID) {}

    private record ListGamesReply(List<GameSummary> games) {}

    private record JoinGameRequest(String playerColor, int gameID) {}

    public AuthData register(String username, String password, String email) throws ResponseException {
        UserData userData = new UserData(username, password, email);
        return makeRequest("POST", "/user", userData, null, AuthData.class);
    }

    public void clear() throws ResponseException {
        makeRequest("DELETE", "/db", null, null, null);
    }

    public AuthData login(String username, String password) throws ResponseException {
        return makeRequest("POST", "/session", new LoginRequest(username, password), null, AuthData.class);
    }

    public void logout(String authToken) throws ResponseException {
        makeRequest("DELETE", "/session", null, authToken, null);
    }

    public int createGame(String authToken, String gameName) throws ResponseException {
        CreateGameReply reply = makeRequest("POST", "/game", new CreateGameRequest(gameName), authToken, CreateGameReply.class);
        return reply.gameID();
    }

    public List<GameSummary> listGames(String authToken) throws ResponseException {
        ListGamesReply reply = makeRequest("GET", "/game", null, authToken, ListGamesReply.class);
        return reply.games();
    }

    public void joinGame(String authToken, String playerColor, int gameID) throws ResponseException {
        makeRequest("PUT", "/game", new JoinGameRequest(playerColor, gameID), authToken, null);
    }
}
