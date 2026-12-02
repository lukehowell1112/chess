package ui;

import chess.ChessBoard;
import chess.ChessGame;
import chess.ChessPiece;
import chess.ChessPosition;

import java.util.Set;

public class BoardDrawing {

    private static String whiteChar(ChessPiece.PieceType type) {
        return switch (type) {
            case ROOK -> EscapeSequences.WHITE_ROOK;
            case BISHOP -> EscapeSequences.WHITE_BISHOP;
            case PAWN -> EscapeSequences.WHITE_PAWN;
            case KNIGHT -> EscapeSequences.WHITE_KNIGHT;
            case QUEEN -> EscapeSequences.WHITE_QUEEN;
            case KING -> EscapeSequences.WHITE_KING;
        };
    }

    private static String blackChar(ChessPiece.PieceType type) {
        return switch (type) {
            case ROOK -> EscapeSequences.BLACK_ROOK;
            case BISHOP -> EscapeSequences.BLACK_BISHOP;
            case PAWN -> EscapeSequences.BLACK_PAWN;
            case KNIGHT -> EscapeSequences.BLACK_KNIGHT;
            case QUEEN -> EscapeSequences.BLACK_QUEEN;
            case KING -> EscapeSequences.BLACK_KING;
        };
    }

    private static String decidePiece(ChessPiece piece) {
        if (piece == null) {
            return EscapeSequences.EMPTY;
        }
        String pieceColor;
        if (piece.getTeamColor().equals(ChessGame.TeamColor.WHITE)) {
            pieceColor = EscapeSequences.SET_TEXT_COLOR_RED;
            return pieceColor + whiteChar(piece.getPieceType()) + EscapeSequences.RESET_TEXT_COLOR;
        }
        pieceColor = EscapeSequences.SET_TEXT_COLOR_BLUE;
        return pieceColor + blackChar(piece.getPieceType()) + EscapeSequences.RESET_TEXT_COLOR;
    }

    private static String buildSquare(int row, int col, ChessPiece piece, boolean highlighted) {
        String background;
        if ((row + col) % 2 == 0) {
            background = EscapeSequences.SET_BG_COLOR_DARK_GREY;
        } else {
            background = EscapeSequences.SET_BG_COLOR_LIGHT_GREY;
        }
        if (highlighted) {
            background = EscapeSequences.SET_BG_COLOR_GREEN;
        }
        return background + decidePiece(piece) + EscapeSequences.RESET_BG_COLOR;
    }

    private static String buildRow(int row, ChessBoard board, boolean whiteView, Set<ChessPosition> highlights) {
        StringBuilder line = new StringBuilder();
        line.append(" ").append(row).append(" ");
        for (int col = 1; col <= 8; col++) {
            int actualCol = whiteView ? col : 9 - col;
            ChessPosition position = new ChessPosition(row, actualCol);
            ChessPiece piece = board.getPiece(position);
            line.append(buildSquare(row, actualCol, piece, highlights.contains(position)));
        }
        line.append(" ").append(row).append(" ");
        line.append("\n");
        return line.toString();
    }

    private static String border(boolean whiteView) {
        if (whiteView) {
            return "    a  b  c  d  e  f  g  h\n";
        }
        return "    h  g  f  e  d  c  b  a\n";
    }

    public static String drawBoard(ChessBoard board, boolean whiteView, Set<ChessPosition> highlights) {
        StringBuilder text = new StringBuilder();
        text.append(border(whiteView));
        for (int i = 1; i <= 8; i++) {
            int row = whiteView ? 9 - i : i;
            text.append(buildRow(row, board, whiteView, highlights));
        }
        text.append(border(whiteView));
        return text.toString();
    }

    public static String drawBoard(ChessBoard board, boolean whiteView) {
        return drawBoard(board, whiteView, Set.of());
    }
}
