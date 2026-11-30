package com.mahennig.async.benchmark;

import java.util.List;
import java.util.Locale;

/** Minimal static SVG charts, so the README pictures need no extra tools. */
final class SvgCharts {

    enum Theme {
        LIGHT("#ffffff", "#191919", "#666666", "#e7e7e7", "#c2c2c2", "#257de0", "#f47230", "#00b894"),
        DARK("#191919", "#efefef", "#9c9c9c", "#303030", "#474747", "#338ced", "#e76624", "#00a888");

        private final String surface;
        private final String ink;
        private final String muted;
        private final String grid;
        private final String axis;
        private final List<String> series;

        Theme(String surface, String ink, String muted, String grid, String axis, String... series) {
            this.surface = surface;
            this.ink = ink;
            this.muted = muted;
            this.grid = grid;
            this.axis = axis;
            this.series = List.of(series);
        }
    }

    record Series(String id, String label, List<Double> values) {
    }

    private static final int WIDTH = 760;

    private final Theme theme;

    SvgCharts(Theme theme) {
        this.theme = theme;
    }

    /** Horizontal bars, one per style, all in one colour because the row labels name them. */
    String bars(String title, String subtitle, List<Benchmark.Result> rows) {
        int left = 150;
        int right = 90;
        int top = 74;
        int row = 30;
        int bar = 18;
        int height = top + rows.size() * row + 16;
        double max = rows.stream().mapToDouble(Benchmark.Result::median).max().orElse(1);

        StringBuilder svg = start(height, title, subtitle);
        for (int i = 0; i < rows.size(); i++) {
            Benchmark.Result result = rows.get(i);
            double width = Math.max(2, result.median() / max * (WIDTH - left - right));
            int y = top + i * row + (row - bar) / 2;
            double radius = Math.min(4, width);

            text(svg, left - 10, y + 13, "end", theme.ink, 13, result.style());
            // square at the baseline, rounded at the data end
            svg.append(format("<path d=\"M%d %d h%.1f q%.1f 0 %.1f %.1f v%.1f q0 %.1f -%.1f %.1f h-%.1f z\" fill=\"%s\"/>%n",
                    left, y, width - radius, radius, radius, radius, bar - 2 * radius,
                    radius, radius, radius, width - radius, theme.series.getFirst()));
            text(svg, left + width + 8, y + 13, "start", theme.muted, 12, label(result.median()));
        }
        line(svg, left, top, left, top + rows.size() * row, theme.axis, 1);
        return svg.append("</svg>\n").toString();
    }

    /** Lines on log-log axes. */
    String lines(String title, String subtitle, List<Integer> sizes, List<Series> series) {
        int left = 70;
        int right = 90;
        int top = 108;
        int bottom = 400;
        double minY = 10;
        double maxY = 100_000;

        StringBuilder svg = start(450, title, subtitle);

        int legendX = 24;
        for (int s = 0; s < series.size(); s++) {
            line(svg, legendX, 76, legendX + 18, 76, theme.series.get(s), 3);
            text(svg, legendX + 26, 80, "start", theme.muted, 12, series.get(s).label());
            legendX += 230;
        }

        for (double tick = minY; tick <= maxY; tick *= 10) {
            double y = scale(tick, minY, maxY, bottom, top);
            line(svg, left, y, WIDTH - right, y, tick == minY ? theme.axis : theme.grid, 1);
            text(svg, left - 8, y + 4, "end", theme.muted, 12, label(tick));
        }
        double[] x = new double[sizes.size()];
        for (int i = 0; i < sizes.size(); i++) {
            x[i] = scale(sizes.get(i), sizes.getFirst(), sizes.getLast(), left + 20, WIDTH - right - 20);
            text(svg, x[i], bottom + 20, "middle", theme.muted, 12, format("%,d", sizes.get(i)));
        }
        text(svg, (left + WIDTH - right) / 2.0, bottom + 40, "middle", theme.muted, 12, "number of calls");
        text(svg, left - 8, top - 10, "end", theme.muted, 12, "ms");

        for (int s = 0; s < series.size(); s++) {
            List<Double> values = series.get(s).values();
            String colour = theme.series.get(s);
            StringBuilder points = new StringBuilder();
            for (int i = 0; i < values.size(); i++) {
                points.append(format("%.1f,%.1f ", x[i], scale(values.get(i), minY, maxY, bottom, top)));
            }
            svg.append(format("<polyline points=\"%s\" fill=\"none\" stroke=\"%s\" stroke-width=\"2\" stroke-linejoin=\"round\"/>%n",
                    points.toString().trim(), colour));
            for (int i = 0; i < values.size(); i++) {
                svg.append(format("<circle cx=\"%.1f\" cy=\"%.1f\" r=\"4.5\" fill=\"%s\" stroke=\"%s\" stroke-width=\"2\"/>%n",
                        x[i], scale(values.get(i), minY, maxY, bottom, top), colour, theme.surface));
            }
            double last = values.getLast();
            text(svg, x[x.length - 1] + 12, scale(last, minY, maxY, bottom, top) + 4,
                    "start", theme.ink, 12, label(last) + " ms");
        }
        return svg.append("</svg>\n").toString();
    }

    private StringBuilder start(int height, String title, String subtitle) {
        StringBuilder svg = new StringBuilder(format(
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\" "
                        + "font-family=\"system-ui, -apple-system, 'Segoe UI', sans-serif\" role=\"img\" aria-label=\"%s\">%n",
                WIDTH, height, WIDTH, height, title));
        svg.append(format("<rect width=\"%d\" height=\"%d\" rx=\"8\" fill=\"%s\"/>%n", WIDTH, height, theme.surface));
        text(svg, 24, 32, "start", theme.ink, 16, title);
        text(svg, 24, 54, "start", theme.muted, 12, subtitle);
        return svg;
    }

    private static double scale(double value, double min, double max, double from, double to) {
        return from + (Math.log10(value) - Math.log10(min)) / (Math.log10(max) - Math.log10(min)) * (to - from);
    }

    private static String label(double millis) {
        if (millis < 1) {
            return format("%.2f", millis);
        }
        return millis < 10 ? format("%.1f", millis) : format("%,.0f", millis);
    }

    private static void text(StringBuilder svg, double x, double y, String anchor, String colour,
                             int size, String content) {
        svg.append(format("<text x=\"%.1f\" y=\"%.1f\" text-anchor=\"%s\" fill=\"%s\" font-size=\"%d\">%s</text>%n",
                x, y, anchor, colour, size, content));
    }

    private static void line(StringBuilder svg, double x1, double y1, double x2, double y2,
                             String colour, int width) {
        svg.append(format("<line x1=\"%.1f\" y1=\"%.1f\" x2=\"%.1f\" y2=\"%.1f\" stroke=\"%s\" stroke-width=\"%d\"/>%n",
                x1, y1, x2, y2, colour, width));
    }

    /** Always a dot as decimal separator, whatever the machine's locale says. */
    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args).replace("\r\n", "\n");
    }
}
