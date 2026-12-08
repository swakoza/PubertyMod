/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

/**
 * Constants of the server API: the channels a server plugin uses to share and control players' looks.
 * The wire format is described in docs/SERVER_API.md.
 */
public final class ServerApi {
    private ServerApi() {}

    /** Version of this protocol; sent by the client in {@link HelloPacket} and by the server in {@link PolicyPacket}. */
    public static final int PROTOCOL_VERSION = 2;

    /** At most this many "key → number" pairs in one appearance packet. */
    public static final int MAX_ENTRIES = 64;
    /** Keys are at most this many characters long. */
    public static final int MAX_KEY_LENGTH = 64;
    /**
     * At most this many players the server can introduce to a client. Each one costs a little memory and a config
     * lookup, so a server cannot make the client do unbounded work by sending made-up UUIDs.
     */
    public static final int MAX_REMOTE_PLAYERS = 1024;

    /** Policy flag: the player may change their own look. */
    public static final int POLICY_EDIT_SELF = 1;
    /** Policy flag: the player may change how other players look on their own screen (local override). */
    public static final int POLICY_EDIT_OTHERS = 1 << 1;
}
