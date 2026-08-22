package com.ludot.config;


public final class GameConstants
{
    // Dice
    public static final byte SIDES = 6;
    public static final byte VALUE_TO_LEAVE_BASE = 6;
    public static final byte MAX_CONSECUTIVE_SIXES = 3;

    // Board
    public static final byte STANDARD_PATH_LENGTH = 52;
    public static final byte HOME_STRETCH_LENGTH = 5;
    public static final byte PIECES_PER_PLAYER = 4;
    public static final byte PLAYER_COUNT = 4;

    // Blockade
    public static final byte MIN_BLOCKADE_SIZE = 2;
    public static final byte MAX_BLOCKADE_SIZE = 4;
    public static final byte FORCED_BREAK_TRIGGER_CONSECUTIVE_SIXES = 3;
    public static final byte FORCED_BREAK_TOTAL_CELLS = 6;

    // Status Effects
    public static final byte ENERGIZED_DURATION_TURNS = 4;
    public static final byte SICK_DURATION_TURNS = 4;
    public static final byte BRIEFING_DURATION_ROUNDS = 4;
    public static final byte BRIEFING_EARLY_RELEASE_TRIGGER_ROLL = 3;
    public static final byte BRIEFING_EARLY_RELEASE_CONSECUTIVE_COUNT = 3;

    // Mystery Cells
    public static final byte SPAWN_DELAY_ROUNDS = 2;
    public static final byte LIFESPAN_ROUNDS = 4;
    /** Offsets are measured clockwise from the yellow Approach cell, which is cell 0. */
    public static final byte ALPHA_OFFSET = 9;
    public static final byte BETA_OFFSET = 27;
    public static final byte GAMMA_OFFSET = 46;

    private GameConstants() {}
}
