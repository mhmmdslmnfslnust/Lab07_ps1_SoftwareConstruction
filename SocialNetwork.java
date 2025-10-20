/* Copyright (c) 2007-2016 MIT 6.005 course staff, all rights reserved.
 * Redistribution of original or derived work requires permission of course staff.
 */
package twitter;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SocialNetwork provides methods that operate on a social network.
 *
 * A social network is represented by a Map<String, Set<String>> where map[A] is
 * the set of people that person A follows on Twitter, and all people are
 * represented by their Twitter usernames. Users can't follow themselves. If A
 * doesn't follow anybody, then map[A] may be the empty set, or A may not even exist
 * as a key in the map; this is true even if A is followed by other people in the network.
 * Twitter usernames are not case sensitive, so "ernie" is the same as "ERNie".
 * A username should appear at most once as a key in the map or in any given
 * map[A] set.
 *
 * DO NOT change the method signatures and specifications of these methods, but
 * you should implement their method bodies, and you may add new public or
 * private methods or classes if you like.
 */
public class SocialNetwork {

    /**
     * Guess who might follow whom, from evidence found in tweets.
     *
     * @param tweets
     *            a list of tweets providing the evidence, not modified by this
     *            method.
     * @return a social network (as defined above) in which Ernie follows Bert
     *         if and only if there is evidence for it in the given list of
     *         tweets.
     *         One kind of evidence that Ernie follows Bert is if Ernie
     *         @-mentions Bert in a tweet. This must be implemented. Other kinds
     *         of evidence may be used at the implementor's discretion.
     *         All the Twitter usernames in the returned social network must be
     *         either authors or @-mentions in the list of tweets.
     */
    public static Map<String, Set<String>> guessFollowsGraph(List<Tweet> tweets) {
        Objects.requireNonNull(tweets, "tweets list must not be null");

        // Map of follower (lowercase) -> set of followed usernames (lowercase)
        Map<String, Set<String>> follows = new HashMap<>();

        // Regex for mentions: @ followed by letters, digits or underscore
        Pattern mentionPattern = Pattern.compile("@([A-Za-z0-9_]+)");

        for (Tweet tweet : tweets) {
            if (tweet == null) {
                continue; // skip null tweets defensively
            }
            String author = tweet.getAuthor();
            if (author == null) {
                continue;
            }
            String authorNorm = author.toLowerCase(Locale.ROOT);

            String text = tweet.getText();
            if (text == null) {
                continue;
            }

            Matcher m = mentionPattern.matcher(text);
            while (m.find()) {
                String mentioned = m.group(1);
                if (mentioned == null || mentioned.isEmpty()) {
                    continue;
                }
                String mentionedNorm = mentioned.toLowerCase(Locale.ROOT);

                // ignore self-mentions
                if (authorNorm.equals(mentionedNorm)) {
                    continue;
                }

                // add mapping author -> mentioned
                follows.computeIfAbsent(authorNorm, k -> new HashSet<>()).add(mentionedNorm);
            }
        }

        // Per spec: It's acceptable for users who follow nobody to not appear as keys.
        // However, ensure that all usernames present (authors or mentions) appear somewhere
        // either as keys or values — currently values exist already.
        // Authors who didn't mention anyone will not be added as keys (allowed by spec).

        return follows;
    }

    /**
     * Find the people in a social network who have the greatest influence, in
     * the sense that they have the most followers.
     *
     * @param followsGraph
     *            a social network (as defined above)
     * @return a list of all distinct Twitter usernames in followsGraph, in
     *         descending order of follower count.
     */
    public static List<String> influencers(Map<String, Set<String>> followsGraph) {
        Objects.requireNonNull(followsGraph, "followsGraph must not be null");

        // Build set of all distinct usernames appearing in the graph (keys and values)
        Set<String> allUsers = new HashSet<>();
        allUsers.addAll(followsGraph.keySet());
        for (Set<String> followed : followsGraph.values()) {
            if (followed != null) {
                allUsers.addAll(followed);
            }
        }

        // Count followers: username -> count of followers
        Map<String, Integer> followerCounts = new HashMap<>();
        for (String user : allUsers) {
            followerCounts.put(user, 0);
        }

        for (Map.Entry<String, Set<String>> entry : followsGraph.entrySet()) {
            Set<String> followed = entry.getValue();
            if (followed == null) continue;
            for (String followedUser : followed) {
                // Only count followers for users that are part of allUsers (defensive)
                followerCounts.computeIfPresent(followedUser, (k, v) -> v + 1);
            }
        }

        // Create list and sort by descending follower count, tie-breaker lexicographic
        List<String> result = new ArrayList<>(allUsers);
        result.sort((u1, u2) -> {
            int c1 = followerCounts.getOrDefault(u1, 0);
            int c2 = followerCounts.getOrDefault(u2, 0);
            if (c1 != c2) {
                return Integer.compare(c2, c1); // descending
            }
            // tie-break deterministically by lexicographic order
            return u1.compareTo(u2);
        });

        return result;
    }

}
