package com.mahennig.async;

import com.mahennig.async.styles.CompletableFutureStyle;
import com.mahennig.async.styles.ForkJoinStyle;
import com.mahennig.async.styles.GathererStyle;
import com.mahennig.async.styles.ParallelStreamStyle;
import com.mahennig.async.styles.PlatformThreadsStyle;
import com.mahennig.async.styles.ReactorStyle;
import com.mahennig.async.styles.SequentialStyle;
import com.mahennig.async.styles.StructuredConcurrencyStyle;
import com.mahennig.async.styles.ThreadPoolStyle;
import com.mahennig.async.styles.VirtualThreadsStyle;

import java.util.List;

public final class Styles {

    private Styles() {
    }

    /** All styles, roughly in the order they appeared in Java. Sequential comes first. */
    public static List<ConcurrencyStyle> all() {
        return List.of(
                new SequentialStyle(),
                new PlatformThreadsStyle(),
                new ThreadPoolStyle(),
                new ForkJoinStyle(),
                new CompletableFutureStyle(),
                new ParallelStreamStyle(),
                new ReactorStyle(),
                new VirtualThreadsStyle(),
                new StructuredConcurrencyStyle(),
                new GathererStyle());
    }
}
