package com.opticacruz.inventario.armazon;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "armazones")
public class Armazon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String marca;

    @Column(name = "codigo_modelo", nullable = false, length = 80)
    private String codigoModelo;

    @Column(nullable = false, length = 120)
    private String variante = "";

    @Column(nullable = false, precision = 10, scale = 0)
    private BigDecimal precio;

    @Column(nullable = false)
    private Integer stock = 0;

    @Column(length = 80)
    private String proveedor;

    @Column(nullable = false)
    private Boolean activo = true;

    @Version
    @Column(nullable = false)
    private Integer version = 0;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected Armazon() {
    }

    public Armazon(String marca, String codigoModelo, String variante, long precio, int stock, String proveedor) {
        this.marca = marca;
        this.codigoModelo = codigoModelo;
        this.variante = variante != null ? variante : "";
        this.precio = BigDecimal.valueOf(precio);
        this.stock = stock;
        this.proveedor = proveedor;
        this.activo = true;
        this.actualizadoEn = Instant.now();
    }

    @PrePersist
    void onCreate() {
        if (this.variante == null) {
            this.variante = "";
        }
        if (this.activo == null) {
            this.activo = true;
        }
        if (this.stock == null) {
            this.stock = 0;
        }
        this.actualizadoEn = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        if (this.variante == null) {
            this.variante = "";
        }
        this.actualizadoEn = Instant.now();
    }

    public Long getId() { return id; }
    public String getMarca() { return marca; }
    public void setMarca(String marca) { this.marca = marca; }
    public String getCodigoModelo() { return codigoModelo; }
    public void setCodigoModelo(String codigoModelo) { this.codigoModelo = codigoModelo; }
    public String getVariante() { return variante; }
    public void setVariante(String variante) { this.variante = variante != null ? variante : ""; }
    public BigDecimal getPrecio() { return precio; }
    public long getPrecioClp() { return precio != null ? precio.longValueExact() : 0L; }
    public void setPrecioClp(long precioClp) { this.precio = BigDecimal.valueOf(precioClp); }
    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }
    public String getProveedor() { return proveedor; }
    public void setProveedor(String proveedor) { this.proveedor = proveedor; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Instant getActualizadoEn() { return actualizadoEn; }
    public void setActualizadoEn(Instant actualizadoEn) { this.actualizadoEn = actualizadoEn; }
}
