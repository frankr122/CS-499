package com.example.project_3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A trie used for searching item names by prefix.
 * Each node represents a character, and completed words are marked at the end.
 * The children are stored in a TreeMap to keep search results alphabetical.
 *
 * Each node also tracks how many words exist below it, making it easier to
 * count matching names without checking every word.
 *
 * This makes searching faster than scanning the entire list each time.
 * It uses more memory than a regular list because each character has its own node.
 */
final class Trie {

    private static final class Node {
        final TreeMap<Character, Node> children = new TreeMap<>();
        boolean terminal;
        int words;   // how many words are stored at or below this node
    }

    private final Node root = new Node();
    private int size;

    /** Returns true if the word was added, false if it was empty or already there. */
    boolean insert(String word) {
        if (word == null || word.isEmpty() || contains(word)) return false;
        Node node = root;
        node.words++;
        for (int i = 0; i < word.length(); i++) {
            node = node.children.computeIfAbsent(word.charAt(i), c -> new Node());
            node.words++;
        }
        node.terminal = true;
        size++;
        return true;
    }

    boolean contains(String word) {
        Node node = find(word);
        return node != null && node.terminal;
    }

    /**
     * Removes a word, then cleans up any branches that no longer lead to a word.
     * Returns true if the word was in the trie.
     */
    boolean remove(String word) {
        if (word == null || word.isEmpty()) return false;

        // Save the path down so we can walk back up and fix the counts.
        List<Node> path = new ArrayList<>(word.length() + 1);
        Node node = root;
        path.add(node);
        for (int i = 0; i < word.length(); i++) {
            node = node.children.get(word.charAt(i));
            if (node == null) return false;
            path.add(node);
        }
        if (!node.terminal) return false;

        node.terminal = false;
        size--;
        for (Node n : path) n.words--;

        // Walk back up and delete nodes that have no words left under them.
        for (int i = word.length(); i > 0; i--) {
            if (path.get(i).words > 0) break;
            path.get(i - 1).children.remove(word.charAt(i - 1));
        }
        return true;
    }

    /** How many stored words start with this prefix. Nothing is visited, so it is O(L). */
    int countWithPrefix(String prefix) {
        Node start = find(prefix == null ? "" : prefix);
        return start == null ? 0 : start.words;
    }

    /** Every word that starts with the prefix, in alphabetical order. An empty prefix returns everything. */
    List<String> withPrefix(String prefix) {
        return withPrefix(prefix, 0);
    }

    /**
     * Same as withPrefix(prefix) but stops after "limit" words (0 or less means no limit).
     * The walk is alphabetical, so these are the first words of the full answer.
     */
    List<String> withPrefix(String prefix, int limit) {
        List<String> results = new ArrayList<>();
        String start = prefix == null ? "" : prefix;
        Node startNode = find(start);
        if (startNode != null) {
            collect(startNode, new StringBuilder(start), results, limit);
        }
        return results;
    }

    /** Removes every word. */
    void clear() {
        root.children.clear();
        root.terminal = false;
        root.words = 0;
        size = 0;
    }

    int size() { return size; }

    // ---- helpers ----

    /** Follows the prefix down from the root. Returns null if the path does not exist. */
    private Node find(String prefix) {
        Node node = root;
        for (int i = 0; i < prefix.length(); i++) {
            node = node.children.get(prefix.charAt(i));
            if (node == null) return null;
        }
        return node;
    }

    /**
     * Depth-first walk. Because the children are in a TreeMap, the words come out
     * in alphabetical order. Returns true once the limit is reached so the caller
     * can stop early.
     */
    private boolean collect(Node node, StringBuilder path, List<String> results, int limit) {
        if (node.terminal) {
            results.add(path.toString());
            if (limit > 0 && results.size() >= limit) return true;
        }
        for (Map.Entry<Character, Node> entry : node.children.entrySet()) {
            path.append(entry.getKey());
            boolean full = collect(entry.getValue(), path, results, limit);
            path.deleteCharAt(path.length() - 1);
            if (full) return true;
        }
        return false;
    }
}
