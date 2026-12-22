package com.systa.product.ingest.entity;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Builds the "key: value" lines that make up a record's text. Null values are left out.
 * Line breaks in keys and values are replaced with spaces, so stored data cannot start a new line.
 */
final class TextLines {

	private static final Pattern LINE_BREAK = Pattern.compile("\\R");

	private TextLines() {
	}

	static void add(List<String> lines, String key, Object value) {
		if (value != null) {
			lines.add(singleLine(key) + ": " + singleLine(String.valueOf(value)));
		}
	}

	private static String singleLine(String text) {
		return LINE_BREAK.matcher(text).replaceAll(" ");
	}
}
