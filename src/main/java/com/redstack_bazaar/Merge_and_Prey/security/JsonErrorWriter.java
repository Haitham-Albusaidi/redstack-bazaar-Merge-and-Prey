package com.redstack_bazaar.Merge_and_Prey.security;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Writes the same JSON shape as ApiErrorResponse from security filters, where controllers are not reached.
 */
final class JsonErrorWriter {

	private JsonErrorWriter() {
	}

	// Writes {"status":..,"message":..,"path":..,"fieldErrors":{}} to the response
	static void write(HttpServletResponse response, int status, String message, String path) throws IOException {
		response.setStatus(status);
		response.setContentType("application/json");
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write("{\"status\":" + status
				+ ",\"message\":\"" + escape(message)
				+ "\",\"path\":\"" + escape(path)
				+ "\",\"fieldErrors\":{}}");
	}

	// Escapes the characters that would break a JSON string
	private static String escape(String value) {
		if (value == null) {
			return "";
		}
		StringBuilder escaped = new StringBuilder();
		for (char c : value.toCharArray()) {
			switch (c) {
				case '"' -> escaped.append("\\\"");
				case '\\' -> escaped.append("\\\\");
				case '\n' -> escaped.append("\\n");
				case '\r' -> escaped.append("\\r");
				case '\t' -> escaped.append("\\t");
				default -> {
					if (c < 0x20) {
						escaped.append(String.format("\\u%04x", (int) c));
					} else {
						escaped.append(c);
					}
				}
			}
		}
		return escaped.toString();
	}
}
