package com.example.project_3;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Before;
import org.junit.Test;

/** Unit tests for the hand-written Trie. Runs on the JVM, no emulator needed. */
public class TrieTest {

    private Trie trie;

    @Before
    public void setUp() {
        trie = new Trie();
    }

    @Test
    public void insertAndContains() {
        assertTrue(trie.insert("apple"));
        assertTrue(trie.contains("apple"));
        assertFalse("a prefix is not a word", trie.contains("app"));
        assertFalse(trie.contains("apples"));
        assertEquals(1, trie.size());
    }

    @Test
    public void insertRejectsDuplicatesAndEmpty() {
        assertTrue(trie.insert("pear"));
        assertFalse(trie.insert("pear"));
        assertFalse(trie.insert(""));
        assertFalse(trie.insert(null));
        assertEquals(1, trie.size());
    }

    @Test
    public void withPrefixIsAlphabeticalRegardlessOfInsertOrder() {
        for (String w : new String[]{"banana", "apple", "app", "apricot", "band"}) trie.insert(w);
        assertEquals(Arrays.asList("app", "apple", "apricot"), trie.withPrefix("ap"));
        assertEquals(Arrays.asList("banana", "band"), trie.withPrefix("ban"));
        assertEquals(Arrays.asList("app", "apple", "apricot", "banana", "band"), trie.withPrefix(""));
    }

    @Test
    public void withPrefixNoMatchReturnsEmpty() {
        trie.insert("apple");
        assertEquals(Collections.emptyList(), trie.withPrefix("z"));
        assertEquals(Collections.emptyList(), trie.withPrefix("applesauce"));
    }

    @Test
    public void removeKeepsWordsThatShareThePath() {
        trie.insert("app");
        trie.insert("apple");
        assertTrue(trie.remove("app"));
        assertFalse(trie.contains("app"));
        assertTrue("apple must survive removal of its prefix word", trie.contains("apple"));
        assertEquals(Collections.singletonList("apple"), trie.withPrefix("app"));
    }

    @Test
    public void removePrunesDeadBranches() {
        trie.insert("apple");
        trie.insert("apricot");
        trie.remove("apricot");
        assertEquals("the 'ricot' branch should be gone", Collections.emptyList(), trie.withPrefix("apr"));
        assertEquals(Collections.singletonList("apple"), trie.withPrefix("ap"));
    }

    @Test
    public void removeMissingWordIsHarmless() {
        trie.insert("apple");
        assertFalse(trie.remove("app"));
        assertFalse(trie.remove("zebra"));
        assertFalse(trie.remove(""));
        assertEquals(1, trie.size());
    }

    @Test
    public void clearEmptiesEverything() {
        trie.insert("a");
        trie.insert("b");
        trie.clear();
        assertEquals(0, trie.size());
        assertEquals(Collections.emptyList(), trie.withPrefix(""));
    }

    @Test
    public void countWithPrefixTracksInsertsAndRemovals() {
        for (String w : new String[]{"app", "apple", "apricot", "banana"}) trie.insert(w);
        assertEquals(4, trie.countWithPrefix(""));
        assertEquals(3, trie.countWithPrefix("ap"));
        assertEquals(1, trie.countWithPrefix("apr"));
        assertEquals(0, trie.countWithPrefix("z"));

        trie.insert("apple");               // duplicate must not inflate counts
        assertEquals(3, trie.countWithPrefix("ap"));

        trie.remove("apple");
        assertEquals(2, trie.countWithPrefix("ap"));
        assertEquals(3, trie.countWithPrefix(""));
        trie.remove("app");
        trie.remove("apricot");
        assertEquals(0, trie.countWithPrefix("ap"));
        assertEquals(1, trie.countWithPrefix(""));
    }

    @Test
    public void countMatchesWhatWithPrefixReturns() {
        for (String w : new String[]{"a", "ab", "abc", "abd", "b"}) trie.insert(w);
        for (String p : new String[]{"", "a", "ab", "abc", "abcd", "b", "c"}) {
            assertEquals("prefix '" + p + "'", trie.withPrefix(p).size(), trie.countWithPrefix(p));
        }
    }

    @Test
    public void limitReturnsTheFirstPageOfTheAlphabeticalAnswer() {
        for (String w : new String[]{"delta", "alpha", "charlie", "bravo", "echo"}) trie.insert(w);
        assertEquals(Arrays.asList("alpha", "bravo"), trie.withPrefix("", 2));
        assertEquals(trie.withPrefix(""), trie.withPrefix("", 0));
        assertEquals(trie.withPrefix(""), trie.withPrefix("", 99));
    }
}
