package com.techmanager.techmanager.controller;

import com.techmanager.techmanager.dto.CajaRequest;
import com.techmanager.techmanager.service.CajaService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/cajas")
public class CajaController {
    private final CajaService service;
    public CajaController(CajaService service) { this.service = service; }

    @GetMapping("/abierta")
    public Map<String, Object> abierta() { return service.abierta(); }

    @GetMapping
    public List<Map<String, Object>> listar() { return service.listar(); }

    @GetMapping("/{id}")
    public Map<String, Object> detalle(@PathVariable Long id) { return service.detalle(id); }

    @PostMapping("/apertura")
    public Map<String, Object> abrir(@Valid @RequestBody CajaRequest.Apertura datos, Principal principal) {
        return service.abrir(datos, principal.getName());
    }

    @PostMapping("/{id}/movimientos")
    public Map<String, Object> movimiento(@PathVariable Long id, @Valid @RequestBody CajaRequest.Movimiento datos, Principal principal) {
        return service.movimiento(id, datos, principal.getName());
    }

    @PostMapping("/{id}/cierre")
    public Map<String, Object> cerrar(@PathVariable Long id, @Valid @RequestBody CajaRequest.Cierre datos, Principal principal) {
        return service.cerrar(id, datos, principal.getName());
    }
}
