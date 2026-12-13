package com.techmanager.techmanager.service.impl;

import com.techmanager.techmanager.entity.*;
import com.techmanager.techmanager.repository.*;
import com.techmanager.techmanager.service.ProductoService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.net.URI;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.util.List;
import java.util.Optional;

@Service
public class ProductoServiceImpl implements ProductoService {
    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final MarcaRepository marcaRepository;

    public ProductoServiceImpl(ProductoRepository productoRepository,
            CategoriaRepository categoriaRepository, MarcaRepository marcaRepository) {
        this.productoRepository = productoRepository;
        this.categoriaRepository = categoriaRepository;
        this.marcaRepository = marcaRepository;
    }

    @Override
    public List<Producto> listarTodos() { return productoRepository.findAll(); }

    @Override
    public Optional<Producto> buscarPorId(Long id) { return productoRepository.findById(id); }

    @Override
    @Transactional
    public Producto guardar(Producto producto) {
        normalizar(producto);
        producto.setId(null);
        producto.setCategoria(resolverCategoria(producto));
        producto.setMarca(resolverMarca(producto));
        if (producto.getActivo() == null) producto.setActivo(true);
        return productoRepository.save(producto);
    }

    @Override
    @Transactional
    public Producto actualizar(Long id, Producto producto) {
        Producto existente = productoRepository.buscarParaActualizar(id)
            .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado"));
        normalizar(producto);
        if (existente.getStock().compareTo(producto.getStock()) != 0)
            throw new IllegalArgumentException("Para cambiar el stock registrá un movimiento");
        if (!existente.getUnidadVenta().equals(producto.getUnidadVenta()) && existente.getStock().signum() != 0)
            throw new IllegalArgumentException("La unidad solo puede cambiarse con stock cero");
        existente.setNombre(producto.getNombre());
        existente.setDescripcion(producto.getDescripcion());
        existente.setPrecioCompra(producto.getPrecioCompra());
        existente.setPrecioVenta(producto.getPrecioVenta());
        existente.setUnidadVenta(producto.getUnidadVenta());
        existente.setStockMinimo(producto.getStockMinimo());
        existente.setImagenUrl(producto.getImagenUrl());
        existente.setMarca(resolverMarca(producto));
        existente.setCategoria(resolverCategoria(producto));
        existente.setActivo(producto.getActivo() == null || producto.getActivo());
        return productoRepository.save(existente);
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        Producto producto = productoRepository.buscarParaActualizar(id)
            .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado"));
        productoRepository.delete(producto);
    }

    private void normalizar(Producto producto) {
        producto.setNombre(producto.getNombre().trim());
        if (producto.getDescripcion() != null) producto.setDescripcion(producto.getDescripcion().trim());
        if ("UNIDAD".equals(producto.getUnidadVenta()) &&
            (producto.getStock().stripTrailingZeros().scale() > 0 || producto.getStockMinimo().stripTrailingZeros().scale() > 0))
            throw new IllegalArgumentException("Los productos por unidad requieren cantidades enteras");
        String url = producto.getImagenUrl();
        if (url == null || url.isBlank()) { producto.setImagenUrl(null); return; }
        if (url.startsWith("data:image/jpeg;base64,")) {
            producto.setImagenUrl(validarFoto(url));
            return;
        }
        try {
            URI uri = URI.create(url.trim());
            if (url.length() > 2048 || !("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null)
                throw new IllegalArgumentException();
            producto.setImagenUrl(url.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("La imagen debe ser una URL HTTP o HTTPS válida");
        }
    }

    // La foto seleccionada se guarda en la columna TEXT imagen_url existente.
    private String validarFoto(String foto) {
        String contenido = foto.substring("data:image/jpeg;base64,".length());
        if (contenido.isEmpty() || contenido.length() > 400000)
            throw new IllegalArgumentException("La fotografía supera el tamaño permitido");
        try {
            byte[] bytes = Base64.getDecoder().decode(contenido);
            if (bytes.length < 4 || bytes.length > 300000 || bytes[0] != (byte) 0xff || bytes[1] != (byte) 0xd8)
                throw new IllegalArgumentException("La fotografía no es un JPEG válido");
            try (var entrada = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
                var lectores = ImageIO.getImageReaders(entrada);
                if (!lectores.hasNext()) throw new IllegalArgumentException("La fotografía no es válida");
                var lector = lectores.next();
                try {
                    lector.setInput(entrada, true, true);
                    if (!"JPEG".equalsIgnoreCase(lector.getFormatName()) || lector.getWidth(0) > 800 || lector.getHeight(0) > 800)
                        throw new IllegalArgumentException("La fotografía debe ser JPEG y medir hasta 800 píxeles");
                    if (lector.read(0) == null) throw new IllegalArgumentException("La fotografía no es válida");
                } finally {
                    lector.dispose();
                }
            }
            return foto;
        } catch (IOException | IllegalArgumentException ex) {
            throw new IllegalArgumentException("La fotografía no es válida o supera el tamaño permitido");
        }
    }

    private Categoria resolverCategoria(Producto producto) {
        if (producto.getCategoria() == null || producto.getCategoria().getId() == null)
            throw new IllegalArgumentException("La categoría es obligatoria");
        return categoriaRepository.findById(producto.getCategoria().getId())
            .orElseThrow(() -> new IllegalArgumentException("Categoría no encontrada"));
    }

    private Marca resolverMarca(Producto producto) {
        if (producto.getMarca() == null || producto.getMarca().getId() == null)
            throw new IllegalArgumentException("La marca es obligatoria");
        return marcaRepository.findById(producto.getMarca().getId())
            .orElseThrow(() -> new IllegalArgumentException("Marca no encontrada"));
    }
}
