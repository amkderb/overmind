package com.ace.overmind.util;

import org.slf4j.LoggerFactory;

/** Tiny logger wrapper with a fixed prefix. */
public final class Logger {
	private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("OverMind");

	private Logger() {}

	public static void init() {}

	public static void info(String msg) {
		LOG.info("[OverMind] {}", msg);
	}

	public static void warn(String msg) {
		LOG.warn("[OverMind] {}", msg);
	}

	public static void error(String msg, Throwable t) {
		LOG.error("[OverMind] {}", msg, t);
	}
}
