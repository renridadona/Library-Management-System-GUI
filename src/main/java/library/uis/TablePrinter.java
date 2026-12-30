package main.java.library.uis;

import java.util.List;

public class TablePrinter {
    public static void print(String[] headers, List<String[]> rows) {
        int cols = headers.length;
        int[] widths = new int[cols];

        // 1. find the widest text in the row array per column, starts with the header
        for (int c = 0; c < cols; c++)
            widths[c] = headers[c].length();
        for (String[] row : rows) {
            for (int c = 0; c < cols; c++)
                widths[c] = Math.max(widths[c], row[c].length());
        }

        // 2. the divider
        StringBuilder sb = new StringBuilder("+");
        for (int w : widths)
            sb.append("-".repeat(w + 2)).append("+");
        String divider = sb.toString();

        // 3. print the result
        System.out.println(divider);
        printRow(headers, widths);
        System.out.println(divider);
        for (String[] row : rows)
            printRow(row, widths);
        System.out.println(divider);
    }

    private static void printRow(String[] cells, int[] widths) {
        StringBuilder sb = new StringBuilder("|");
        for (int c = 0; c < cells.length; c++) {
            sb.append(" ").append(String.format("%-" + widths[c] + "s", cells[c])).append(" |");
        }
        System.out.println(sb);
    }
}