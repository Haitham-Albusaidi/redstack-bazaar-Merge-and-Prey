package com.redstack_bazaar.Merge_and_Prey.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;

/**
 * Returns 403 with the shared error JSON when a logged-in user lacks permission.
 */
public class JsonAccessDeniedHandler implements AccessDeniedHandler {

	// Writes the 403 response
	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException accessDeniedException) throws IOException {
		JsonErrorWriter.write(response, HttpServletResponse.SC_FORBIDDEN,
				"You do not have permission to do this", request.getRequestURI());
	}
}
