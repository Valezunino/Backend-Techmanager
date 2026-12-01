package com.techmanager.techmanager.controller;

import com.techmanager.techmanager.dto.VentaRequest;
import com.techmanager.techmanager.service.VentaService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/ventas")
public class VentaController {
    private final VentaService service;
    public VentaController(VentaService service) { this.service = service; }

    @GetMapping
    public List<Map<String, Object>> listar() { return service.listar(); }

    @GetMapping("/{id}")
    public Map<String, Object> detalle(@PathVariable Long id) { return service.detalle(id); }

    @PostMapping
    public Map<String, Object> registrar(@Valid @RequestBody VentaRequest request, Principal principal) {
        return service.registrar(request, principal.getName());
    }
}
