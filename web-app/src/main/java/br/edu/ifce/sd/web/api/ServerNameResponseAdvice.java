package br.edu.ifce.sd.web.api;

import br.edu.ifce.sd.web.config.WebProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * RF07: acrescenta o campo {@code servidor} (ex.: {@code "WEB-01"}) a toda resposta JSON
 * de {@code /api}, inclusive respostas de erro. As respostas da API são sempre objetos.
 */
@RestControllerAdvice
public class ServerNameResponseAdvice implements ResponseBodyAdvice<Object> {

    public static final String FIELD = "servidor";

    private final ObjectMapper objectMapper;
    private final String serverName;

    public ServerNameResponseAdvice(ObjectMapper objectMapper, WebProperties properties) {
        this.objectMapper = objectMapper;
        this.serverName = properties.serverName();
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return MappingJackson2HttpMessageConverter.class.isAssignableFrom(converterType);
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
                                  Class<? extends HttpMessageConverter<?>> converterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        if (body == null || !request.getURI().getPath().startsWith("/api")) {
            return body;
        }
        JsonNode tree = objectMapper.valueToTree(body);
        if (!(tree instanceof ObjectNode fields)) {
            return body;
        }
        ObjectNode result = objectMapper.createObjectNode();
        result.put(FIELD, serverName);
        fields.remove(FIELD);
        result.setAll(fields);
        return result;
    }
}
