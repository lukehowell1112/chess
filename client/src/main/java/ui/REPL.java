package ui;

import client.ResponseException;
import client.ServerFacade;

import java.util.Scanner;

public class REPL {
    private final ServerFacade facade;
    private PreLogin preLoginClient;
    private PostLogin postLoginClient;
    private InputHandler current;

    public REPL(ServerFacade facade) {
        this.facade = facade;
        this.preLoginClient = new PreLogin(facade);
        current = preLoginClient;
    }

    public void repl() {
        Scanner scanner = new Scanner(System.in);
        String line = "";
        while (!line.equals("quit")) {
            System.out.print("> ");
            line = scanner.nextLine();
            ResultType result = current.eval(line);
            System.out.println(result.reply());
            if (result.destination() != Destination.CURRENT_SCREEN) {swapClient(result);}
        }
    }

    private void swapClient(ResultType result) {
        switch (result.destination()) {
            case PRELOGIN -> current = preLoginClient;
            case POSTLOGIN -> {
                if (current == preLoginClient) {
                    postLoginClient = new PostLogin(facade, preLoginClient.getAuthToken());
                }
                current = postLoginClient;
            }
            case GAMEPLAY -> {
                try {
                    current = new Gameplay(preLoginClient.getAuthToken(),
                            postLoginClient.getGameID(),
                            postLoginClient.isWhiteView(),
                            facade.getServerUrl());
                } catch (ResponseException e) {
                    System.out.println(e.getMessage());
                }
            }
        }
    }
}

