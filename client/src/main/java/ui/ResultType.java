package ui;

public record ResultType(String reply, Destination destination) {
    public ResultType (String reply) {
        this(reply, Destination.CURRENT_SCREEN);
    }
}
