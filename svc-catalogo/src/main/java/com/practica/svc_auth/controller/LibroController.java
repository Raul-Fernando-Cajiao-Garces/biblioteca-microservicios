package com.practica.svc_auth.controller;

import com.practica.svc_auth.model.Libro;
import com.practica.svc_auth.repository.LibroRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@RestController
public class LibroController {

    private final LibroRepository libroRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public LibroController(LibroRepository libroRepository,
                           StringRedisTemplate redisTemplate,
                           ObjectMapper objectMapper) {
        this.libroRepository = libroRepository;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/catalogo/health")
    public Map<String, Object> health() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "UP");
        status.put("service", "svc-catalogo");
        status.put("port", 8091);
        return status;
    }

    @PostMapping("/libros")
    public ResponseEntity<Libro> crearLibro(@RequestBody Libro libro) {
        Libro guardado = libroRepository.save(libro);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    @GetMapping("/libros/{isbn}")
    public ResponseEntity<Map<String, Object>> obtenerLibro(@PathVariable String isbn) {
        long inicio = System.currentTimeMillis();
        String cacheKey = "libro:" + isbn;

        String cachedJson = redisTemplate.opsForValue().get(cacheKey);
        if (cachedJson != null) {
            Libro libro = objectMapper.readValue(cachedJson, Libro.class);
            long duracion = System.currentTimeMillis() - inicio;

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("fuente", "CACHE Redis (~2ms)");
            respuesta.put("tiempoMs", duracion);
            respuesta.put("datos", libro);
            return ResponseEntity.ok(respuesta);
        }

        Optional<Libro> encontrado = libroRepository.findById(isbn);
        if (encontrado.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Libro libro = encontrado.get();
        String json = objectMapper.writeValueAsString(libro);
        redisTemplate.opsForValue().set(cacheKey, json, Duration.ofSeconds(60));
        long duracion = System.currentTimeMillis() - inicio;

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("fuente", "BASE DE DATOS (~80ms)");
        respuesta.put("tiempoMs", duracion);
        respuesta.put("datos", libro);
        return ResponseEntity.ok(respuesta);
    }
}
