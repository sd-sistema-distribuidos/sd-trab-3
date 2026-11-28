package br.edu.ifce.sd.web.api;

import br.edu.ifce.sd.web.config.WebProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** RF07: toda resposta leva o header {@code X-Server-Name} com a instância que atendeu. */
@Component
public class ServerNameFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Server-Name";

    private final String serverName;

    public ServerNameFilter(WebProperties properties) {
        this.serverName = properties.serverName();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(HEADER, serverName);
        chain.doFilter(request, response);
    }
}
