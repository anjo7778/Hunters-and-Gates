package com.huntersandgates.client.settings;

/** Keeps dynamic campaign choices above the navigation row at supported GUI sizes. */
record StoryControlLayout(int columns, int rows, int buttonWidth, int reservedHeight) {
    static StoryControlLayout forChoices(int width, int count) {
        if (width < 1 || count < 0 || count > 8) throw new IllegalArgumentException("Invalid story controls");
        int columns = Math.max(1, Math.min(Math.max(1, count), Math.min(4, (width + 4) / 100)));
        int rows = Math.max(1, (count + columns - 1) / columns);
        return new StoryControlLayout(columns, rows, (width - (columns - 1) * 4) / columns, 40 + (rows - 1) * 24);
    }
    int x(int left, int index) { return left + index % columns * (buttonWidth + 4); }
    int y(int height, int index) { return height - 54 - (rows - 1) * 24 + index / columns * 24; }
}
