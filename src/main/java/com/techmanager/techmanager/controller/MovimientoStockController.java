package com.techmanager.techmanager.controller;

import com.techmanager.techmanager.dto.MovimientoStockRequest;
import com.techmanager.techmanager.service.MovimientoStockService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/movimientos-stock")
public class MovimientoStockController {
    private final MovimientoStockService service;
    public MovimientoStockController(MovimientoStockService service) { this.service = service; }

    @GetMapping("/{productoId}")
    public List<Map<String, Object>> listar(@PathVariable Long productoId) { return service.listar(productoId); }

    @PostMapping
    public Map<String, Object> registrar(@Valid @RequestBody MovimientoStockRequest request, Principal principal) {
        return service.registrar(request, principal.getName());
    }
}
