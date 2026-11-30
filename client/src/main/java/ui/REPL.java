package ui;

import client.ServerFacade;

import java.util.Scanner;

public class REPL {
    private final ServerFacade facade;
    private PreLogin preLoginClient;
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
            case POSTLOGIN -> current = new PostLogin(facade, preLoginClient.getAuthToken());
        }
    }
}

