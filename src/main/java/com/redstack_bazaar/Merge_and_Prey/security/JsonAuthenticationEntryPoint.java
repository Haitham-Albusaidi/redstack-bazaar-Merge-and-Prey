package com.redstack_bazaar.Merge_and_Prey.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import java.io.IOException;

/**
 * Returns 401 with the shared error JSON when the caller is not logged in or the login is wrong.
 */
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

	// Writes the 401 response and asks the client for HTTP Basic credentials
	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) throws IOException {
		response.setHeader("WWW-Authenticate", "Basic realm=\"RedStack Bazaar\"");
		JsonErrorWriter.write(response, HttpServletResponse.SC_UNAUTHORIZED,
				"Login required", request.getRequestURI());
	}
}
