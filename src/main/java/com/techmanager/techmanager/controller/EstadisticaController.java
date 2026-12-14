package com.techmanager.techmanager.controller;

import com.techmanager.techmanager.service.EstadisticaService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/estadisticas")
public class EstadisticaController {
    private final EstadisticaService service;
    public EstadisticaController(EstadisticaService service) { this.service = service; }

    @GetMapping("/diarias")
    public Map<String, Object> diaria(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return service.diaria(fecha);
    }

    @GetMapping("/periodo")
    public Map<String, Object> periodo(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return service.periodo(desde, hasta);
    }
}
