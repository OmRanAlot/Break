package com.Break.uninstall;

/**
 * PauseScreen
 * -----------
 * What one full-screen pause says and how it behaves. {@link UninstallLockOverlay} shows
 * it; the same screen serves the uninstall page and Break's accessibility page.
 *
 * Logging: none.
 */
public final class PauseScreen {

    /** Searchable log marker, such as "[UNINSTALL_WATCH]". */
    final String logPrefix;
    /** Rotating messages, never empty. */
    final String[] messages;
    final String keepLabel;
    /** Label of the discouraged button that appears after the wait. */
    final String proceedLabel;
    /** How long the pause stays away after the user chooses to proceed. */
    final long proceedSuppressMs;
    /** Whether proceeding needs the user's typed phrase, when they have set one. */
    final boolean asksForPhrase;

    public PauseScreen(String logPrefix, String[] messages, String keepLabel,
            String proceedLabel, long proceedSuppressMs, boolean asksForPhrase) {
        this.logPrefix = logPrefix;
        this.messages = messages.clone();
        this.keepLabel = keepLabel;
        this.proceedLabel = proceedLabel;
        this.proceedSuppressMs = proceedSuppressMs;
        this.asksForPhrase = asksForPhrase;
    }
}
