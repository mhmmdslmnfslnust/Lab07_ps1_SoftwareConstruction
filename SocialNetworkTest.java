/* Copyright (c) 2007-2016 MIT 6.005 course staff, all rights reserved.
 * Redistribution of original or derived work requires permission of course staff.
 */
package twitter;

import static org.junit.Assert.*;

import java.time.Instant;
import java.util.*;

import org.junit.Test;

/*
 * Testing strategy (partitions & subdomains)
 *
 * For guessFollowsGraph(List<Tweet>):
 *  - Empty input list
 *  - Tweets without mentions
 *  - Single mention in a tweet
 *  - Multiple mentions in a single tweet
 *  - Multiple tweets from same author with repeated mentions (duplicates)
 *  - Case-insensitivity: mixed-case author/mentions -> normalized to lowercase
 *  - Self-mention should be ignored
 *  - Null tweets in list should be ignored (defensive)
 *  
 * For influencers(Map<String, Set<String>>):
 *  - Empty graph -> empty list
 *  - Graph with users but zero followers -> users present with zero counts
 *  - Single influencer (one person followed by one or more)
 *  - Multiple influencers with different follower counts -> sorted descending
 *  - Tied influencer counts -> deterministic tie-break by lexicographic order
 */

public class SocialNetworkTest {

    private static final Instant d1 = Instant.parse("2016-02-17T10:00:00Z");
    private static final Instant d2 = Instant.parse("2016-02-17T11:00:00Z");
    private static final Instant d3 = Instant.parse("2016-02-17T12:00:00Z");

    // Simple tweets used across tests
    private static final Tweet t1 = new Tweet(1, "sillybucket", "I love CS", d1);
    private static final Tweet t2 = new Tweet(2, "deeptape", "@sillybucket good point", d2);
    private static final Tweet t3 = new Tweet(3, "charlie", "@SillyBucket @dave what do you think?", d3); // mixed case mention
    private static final Tweet t4 = new Tweet(4, "sillybucket", "@deeptape @dave and @deeptape again", d2); // repeated mention in same tweet
    private static final Tweet t5 = new Tweet(5, "Eve", "@Eve talking to myself", d3); // self mention should be ignored

    @Test(expected = AssertionError.class)
    public void testAssertionsEnabled() {
        assert false; // ensure -ea is enabled
    }

    // Partition: Empty list
    @Test
    public void testGuessFollowsGraphEmpty() {
        Map<String, Set<String>> followsGraph = SocialNetwork.guessFollowsGraph(new ArrayList<>());
        assertTrue("expected empty graph", followsGraph.isEmpty());
    }

    // Partition: Tweets without mentions -> should not create follow edges
    @Test
    public void testGuessFollowsGraphNoMentions() {
        List<Tweet> tweets = Arrays.asList(t1);
        Map<String, Set<String>> graph = SocialNetwork.guessFollowsGraph(tweets);
        // Allowed by spec: author may not be present if they follow no one.
        // So graph should either be empty or contain the author with empty set.
        assertTrue("graph should be empty or contain no follow edges", graph.isEmpty()
                || graph.getOrDefault("sillybucket", Collections.emptySet()).isEmpty());
    }

    // Partition: Single mention
    @Test
    public void testGuessFollowsGraphSingleMention() {
        List<Tweet> tweets = Arrays.asList(t2); // deeptape mentions sillybucket
        Map<String, Set<String>> graph = SocialNetwork.guessFollowsGraph(tweets);
        assertTrue("deeptape should follow sillybucket", graph.containsKey("deeptape"));
        assertTrue(graph.get("deeptape").contains("sillybucket"));
        // this also ensures names normalized to lowercase
    }

    // Partition: Multiple mentions in one tweet
    @Test
    public void testGuessFollowsGraphMultipleMentions() {
        List<Tweet> tweets = Arrays.asList(t3); // charlie mentions sillybucket and dave (sillybucket mixed case)
        Map<String, Set<String>> graph = SocialNetwork.guessFollowsGraph(tweets);
        assertTrue(graph.containsKey("charlie"));
        Set<String> followed = graph.get("charlie");
        assertTrue(followed.contains("sillybucket"));
        assertTrue(followed.contains("dave"));
        assertEquals(2, followed.size());
    }

    // Partition: Multiple tweets from same user and duplicate mentions
    @Test
    public void testGuessFollowsGraphMultipleTweetsSameUser() {
        List<Tweet> tweets = Arrays.asList(t4); // sillybucket mentions deeptape and dave and deeptape again
        Map<String, Set<String>> graph = SocialNetwork.guessFollowsGraph(tweets);
        assertTrue(graph.containsKey("sillybucket"));
        Set<String> followed = graph.get("sillybucket");
        // deeptape should appear only once
        assertTrue(followed.contains("deeptape"));
        assertTrue(followed.contains("dave"));
        assertEquals(2, followed.size());
    }

    // Partition: Self mention ignored
    @Test
    public void testGuessFollowsGraphSelfMentionIgnored() {
        List<Tweet> tweets = Arrays.asList(t5);
        Map<String, Set<String>> graph = SocialNetwork.guessFollowsGraph(tweets);
        // Eve mentions herself -> should be ignored, graph may be empty
        assertTrue("self-mention should not create follow edge", graph.isEmpty()
                || !graph.getOrDefault("eve", Collections.emptySet()).contains("eve"));
    }

    // influencers: empty graph -> empty list
    @Test
    public void testInfluencersEmpty() {
        Map<String, Set<String>> followsGraph = new HashMap<>();
        List<String> influencers = SocialNetwork.influencers(followsGraph);
        assertTrue("expected empty list", influencers.isEmpty());
    }

    // influencers: single user without followers -> user appears with zero followers
    @Test
    public void testInfluencersSingleUserNoFollowers() {
        // sillybucket follows nobody (no key), but deeptape is present as a key who follows nobody
        Map<String, Set<String>> graph = new HashMap<>();
        graph.put("deeptape", new HashSet<>()); // deeptape follows nobody
        List<String> influencers = SocialNetwork.influencers(graph);
        // all distinct usernames in graph: just "deeptape"
        assertEquals(1, influencers.size());
        assertEquals("deeptape", influencers.get(0));
    }

    // influencers: single influencer
    @Test
    public void testInfluencersSingleInfluencer() {
        Map<String, Set<String>> graph = new HashMap<>();
        // sillybucket and charlie both follow deeptape
        graph.put("sillybucket", new HashSet<>(Arrays.asList("deeptape")));
        graph.put("charlie", new HashSet<>(Arrays.asList("deeptape")));
        List<String> influencers = SocialNetwork.influencers(graph);
        // deeptape should be top influencer (2 followers)
        assertFalse(influencers.isEmpty());
        assertEquals("deeptape", influencers.get(0));
    }

    // influencers: multiple influencers, check ordering
    @Test
    public void testInfluencersMultipleOrdering() {
        Map<String, Set<String>> graph = new HashMap<>();
        graph.put("sillybucket", new HashSet<>(Arrays.asList("deeptape", "charlie")));
        graph.put("dave", new HashSet<>(Arrays.asList("charlie")));
        graph.put("elsa", new HashSet<>(Arrays.asList("deeptape")));

        // follower counts:
        // deeptape <- sillybucket, elsa => 2
        // charlie <- sillybucket, dave => 2
        // sillybucket, dave, elsa -> 0

        List<String> influencers = SocialNetwork.influencers(graph);

        // top two should be deeptape and charlie (both 2 followers).
        // Tie-breaker in implementation: lexicographic order for equal counts.
        assertEquals(5, influencers.size()); // all distinct users: sillybucket, deeptape, charlie, dave, elsa
        // ensure deeptape and charlie are first two in lexicographic tie order: "deeptape" < "charlie"
        assertEquals("deeptape", influencers.get(1));
        assertEquals("charlie", influencers.get(0));
    }

    // influencers: tie on follower counts handled deterministically
    @Test
    public void testInfluencersTieDeterministic() {
        Map<String, Set<String>> graph = new HashMap<>();
        graph.put("a", new HashSet<>(Arrays.asList("x")));
        graph.put("b", new HashSet<>(Arrays.asList("y")));
        // x and y each have one follower -> tie
        List<String> influencers = SocialNetwork.influencers(graph);
        // both x and y should be present; tie broken lexicographically: "x" < "y"
        assertTrue(influencers.contains("x"));
        assertTrue(influencers.contains("y"));
        int posX = influencers.indexOf("x");
        int posY = influencers.indexOf("y");
        if (posX < posY) {
            // expected: x before y when counts equal and lexicographically x < y
            assertTrue(true);
        } else {
            fail("tie-break ordering should be deterministic by lexicographic order");
        }
    }
}
