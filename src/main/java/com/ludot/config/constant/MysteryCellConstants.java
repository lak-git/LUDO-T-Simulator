package com.ludot.config.constant;

import com.ludot.model.position.StandardPath;


public final class MysteryCellConstants
{
    public static final byte SPAWN_DELAY_ROUNDS = 2;
    public static final byte LIFESPAN_ROUNDS = 4;
    /**
     * Offsets are measured COUNTERCLOCKWISE from the yellow approach cell
     * (StandardPath 46), which is the zero reference (T-11): alpha = (46 - 9)
     * mod 52 = 37, beta = (46 - 27) mod 52 = 19, gamma = (46 - 46) mod 52 = 0.
     */
    public static final byte ALPHA_OFFSET = 9;
    public static final byte BETA_OFFSET = 27;
    public static final byte GAMMA_OFFSET = 46;

    private MysteryCellConstants() {}

    /** The standard-path cell {@code offset} cells COUNTERCLOCKWISE from the yellow approach cell (46). */
    public static StandardPath destination(byte offset)
    {
        return new StandardPath((byte) ((46 - offset + BoardConstants.STANDARD_PATH_LENGTH * 2)
            % BoardConstants.STANDARD_PATH_LENGTH));
    }
}
