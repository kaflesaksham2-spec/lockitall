package com.lockitall.app.loki

import kotlin.random.Random

/**
 * Loki's name library. Curated special names plus a large pool built from
 * titles and cores, so every phone gets its own memorable mascot name and the
 * app does not hand out the same name again until the pool is used up.
 */
object LokiNames {

    /** Hand-written names. Every example name from the product brief is here. */
    val specials: List<String> = listOf(
        "Focus Goblin", "The Productivity Beast", "Loki Junior", "Lord Lockington",
        "Sir Distraction Slayer", "Sir No-Scrolling", "Professor Focus", "Captain Discipline",
        "Lord Sleepy", "Master of Missions", "Baron von Bedtime", "Duchess of Deep Work",
        "Captain Checkmark", "Sir Scrolls-a-Lot", "The Streak Whisperer", "Queen of Quiet Hours",
        "Agent Anti-Doomscroll", "Coach Consistency", "Major Motivation", "Lord of the Locks",
        "Keeper of the Flame", "The Focus Wizard", "Captain Calm", "Sergeant Study",
        "Doctor Discipline", "Chief Chill", "Baron Breathe", "Lady Lockheart",
        "Sir Steps-A-Lot", "Master of Breaths", "Captain Photo Finish", "Professor Punctual",
        "Major Momentum", "Duchess of Done", "Goblin of Goals", "Wizard of Waking Up",
        "Sheriff Screen-Free", "Pilot of Pomodoro", "Dame Discipline", "Squire Streak",
        "The Mission Maestro", "Captain No-Distraction", "Lord Focusington", "Professor Points",
        "Goblin of Gratitude", "The Bed-Making Bandit", "Sir Snooze-Begone", "The Grass-Touching Great",
        "Knight of Nine Hours", "Baron of Breaths", "The Homework Hunter", "Ranger of Reading",
        "Master of One More", "The Tiny-Habit Titan", "Duchess of Dailies", "Loki the Ledger Lord",
        "Loki the Loop", "Little Loki", "Loki Bean", "Loki the Legend", "Loki O'Clock",
        "Loki Snacksize", "Loki the Loud", "Loki the Lamp", "Loki of the Locks",
        "The Lock-Smashing Legend", "Professor Procrastination-Free", "Captain Deep-Work",
        "The Three-Minute Miracle", "Lord of the List", "The Last-Minute Legend",
        "Chief of Tiny Wins", "Baron of the Block List"
    )

    private val titles: List<String> = listOf(
        "Lord", "Lady", "Sir", "Dame", "Captain", "Professor", "Doctor", "Master",
        "Mistress", "Chief", "Baron", "Baroness", "Duke", "Duchess", "Count", "Countess",
        "General", "Admiral", "Major", "Coach", "Guru", "Sensei", "Champion", "Guardian",
        "Ranger", "Wizard", "Knight", "Pilot", "Mayor", "Sheriff", "Agent", "Inspector",
        "Director", "Sultan", "Sultana", "Emperor", "Empress", "Squire", "Commander", "Pirate"
    )

    private val cores: List<String> = listOf(
        "Lockington", "Focus", "Discipline", "Sleepy", "Missions", "Momentum",
        "Consistency", "Motivation", "Calm", "Cheer", "Spark", "Streak", "Pixel",
        "Pencil", "Pages", "Pushups", "Sunrise", "Moonlight", "Breathe", "Gratitude",
        "Steps", "Study", "Quiet", "Clock", "Compass", "Lantern", "Thunder", "Checkmark",
        "Deep Work", "One-More", "Tiny Wins", "Lockwood", "Lockheart", "Focusworth",
        "Grindstone", "Pomodoro", "Pillowfort", "Wakefield", "Do-It-Now", "Five-Minutes",
        "Golden Hour", "Bedtime", "Bookworm", "Firefly", "Biscuit", "Noodles",
        "Locksmith", "Quiet Hours", "Early Bird", "Night Owl"
    )

    /** All names, specials first, then title + core combinations. No duplicates. */
    val all: List<String> = buildList {
        val seen = LinkedHashSet<String>()
        specials.forEach { seen.add(it) }
        for (t in titles) for (c in cores) seen.add("$t $c")
        addAll(seen)
    }

    const val MODE_RANDOM = "random"
    const val MODE_CURATED = "curated"

    /**
     * Picks a new name that is not the current name and was not used yet.
     * When the whole pool is exhausted, the used set starts again.
     * Returns the new name and the updated used set.
     */
    fun pick(used: Set<String>, current: String?, rng: Random = Random.Default, curatedOnly: Boolean = false): Pair<String, Set<String>> {
        val pool = if (curatedOnly) specials else all
        fun available(base: Set<String>): List<String> =
            pool.filter { it != current && it !in base }
        var base = used.filter { it != current }.toSet()
        var options = available(base)
        if (options.isEmpty()) {
            base = emptySet()
            options = available(base)
        }
        if (options.isEmpty()) return (current ?: pool.firstOrNull() ?: "Loki") to base
        val name = options[rng.nextInt(options.size)]
        return name to (base + name)
    }
}
