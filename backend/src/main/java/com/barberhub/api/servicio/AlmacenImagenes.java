package com.barberhub.api.servicio;

import com.barberhub.api.config.BarberHubProperties;
import com.barberhub.api.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Guarda avatares y fotos en disco (solo JPEG/PNG, máx. 2 MB) y devuelve la URL pública /uploads/... */
@Service
public class AlmacenImagenes {

    private static final Map<String, String> TIPOS = Map.of("image/jpeg", "jpg", "image/png", "png");
    private final Path raiz;

    public AlmacenImagenes(BarberHubProperties props) {
        this.raiz = Path.of(props.directorioSubidas()).toAbsolutePath().normalize();
    }

    public String guardar(String carpeta, int id, MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw ApiException.datosNoValidos("Selecciona una imagen", List.of());
        }
        String extension = TIPOS.get(archivo.getContentType());
        if (extension == null) {
            throw ApiException.datosNoValidos("La imagen debe ser JPG o PNG", List.of());
        }
        if (archivo.getSize() > 2 * 1024 * 1024) {
            throw ApiException.datosNoValidos("La imagen no puede superar 2 MB", List.of());
        }
        // Nombre generado por el servidor: nunca se usa el nombre que envía el cliente
        String nombre = id + "-" + UUID.randomUUID().toString().substring(0, 8) + "." + extension;
        try {
            Path destino = raiz.resolve(carpeta).resolve(nombre).normalize();
            Files.createDirectories(destino.getParent());
            try (var in = archivo.getInputStream()) {
                Files.copy(in, destino, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return "/uploads/" + carpeta + "/" + nombre;
    }
}
