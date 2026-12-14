package com.barberhub.api.config;

import com.barberhub.api.seguridad.UsuarioActualResolver;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.util.List;

/** Resuelve UsuarioActual en los controladores y sirve las imágenes subidas (avatares y fotos de barberos) en /uploads/**. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final BarberHubProperties props;

    public WebConfig(BarberHubProperties props) {
        this.props = props;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new UsuarioActualResolver());
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String ruta = Path.of(props.directorioSubidas()).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**").addResourceLocations(ruta);
    }
}
