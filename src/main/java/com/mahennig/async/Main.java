package com.mahennig.async;

import com.mahennig.async.demos.BackpressureDemo;
import com.mahennig.async.demos.ComparisonDemo;
import com.mahennig.async.demos.CompositionDemo;
import com.mahennig.async.demos.ContextDemo;
import com.mahennig.async.demos.FailureDemo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Runs all demos, or only the ones named on the command line. */
public final class Main {

    @FunctionalInterface
    private interface Demo {
        void run() throws Exception;
    }

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        Map<String, Demo> demos = new LinkedHashMap<>();
        demos.put("compare", ComparisonDemo::run);
        demos.put("failure", FailureDemo::run);
        demos.put("composition", CompositionDemo::run);
        demos.put("backpressure", BackpressureDemo::run);
        demos.put("context", ContextDemo::run);

        List<String> selected = args.length == 0 ? List.copyOf(demos.keySet()) : List.of(args);
        for (String name : selected) {
            Demo demo = demos.get(name);
            if (demo == null) {
                System.err.println("Unknown demo '" + name + "'. Available: " + String.join(", ", demos.keySet()));
                System.exit(1);
            }
            System.out.printf("%n=== %s ===%n", name);
            demo.run();
        }
    }
}
