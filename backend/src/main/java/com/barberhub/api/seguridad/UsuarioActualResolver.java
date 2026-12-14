package com.barberhub.api.seguridad;

import org.springframework.core.MethodParameter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Permite declarar "UsuarioActual usuario" como parámetro en los controladores. */
public class UsuarioActualResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType().equals(UsuarioActual.class);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mav, NativeWebRequest request,
                                  WebDataBinderFactory binderFactory) {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
            return desdeJwt(token.getToken());
        }
        return null;
    }

    public static UsuarioActual desdeJwt(Jwt jwt) {
        Object barberia = jwt.getClaims().get("barberiaId");
        Integer barberiaId = barberia instanceof Number n ? n.intValue() : null;
        return new UsuarioActual(Integer.parseInt(jwt.getSubject()), jwt.getClaimAsString("rol"), barberiaId);
    }
}
