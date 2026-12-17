package com.opticacruz.inventario.armazon;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

    @Column(name = "marca_id", nullable = false)
    private Long marcaId;

    @Column(nullable = false, length = 80)
    private String marca;

    @Column(name = "codigo_modelo", nullable = false, length = 80)
    private String codigoModelo;

    @Column(nullable = false, length = 120)
    private String variante = "";

    @Column(nullable = false, precision = 10, scale = 0)
    private BigDecimal precio;

    @Column(nullable = false, precision = 10, scale = 0)
    private BigDecimal costo = BigDecimal.ZERO;

    @Column(nullable = false)
    private Integer stock = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UbicacionArmazon ubicacion = UbicacionArmazon.SALA_VENTA;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_armazon", nullable = false, length = 15)
    private TipoArmazon tipoArmazon = TipoArmazon.OPTICO;

    @Enumerated(EnumType.STRING)
    @Column(name = "material_armazon", nullable = false, length = 20)
    private MaterialArmazon materialArmazon = MaterialArmazon.NO_ESPECIFICADO;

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

    public Armazon(
            Long marcaId,
            String marca,
            String codigoModelo,
            String variante,
            long precio,
            long costo,
            int stock,
            UbicacionArmazon ubicacion,
            String proveedor
    ) {
        this(marcaId, marca, codigoModelo, variante, precio, costo, stock, ubicacion,
                TipoArmazon.OPTICO, MaterialArmazon.NO_ESPECIFICADO, proveedor);
    }

    public Armazon(
            Long marcaId,
            String marca,
            String codigoModelo,
            String variante,
            long precio,
            long costo,
            int stock,
            UbicacionArmazon ubicacion,
            TipoArmazon tipoArmazon,
            MaterialArmazon materialArmazon,
            String proveedor
    ) {
        this.marcaId = marcaId;
        this.marca = marca;
        this.codigoModelo = codigoModelo;
        this.variante = variante != null ? variante : "";
        this.precio = BigDecimal.valueOf(precio);
        this.costo = BigDecimal.valueOf(costo);
        this.stock = stock;
        this.ubicacion = ubicacion != null ? ubicacion : UbicacionArmazon.SALA_VENTA;
        this.tipoArmazon = tipoArmazon != null ? tipoArmazon : TipoArmazon.OPTICO;
        this.materialArmazon = materialArmazon != null ? materialArmazon : MaterialArmazon.NO_ESPECIFICADO;
        this.proveedor = proveedor;
        this.activo = true;
        this.actualizadoEn = Instant.now();
    }

    @PrePersist
    void onCreate() {
        if (this.variante == null) this.variante = "";
        if (this.costo == null) this.costo = BigDecimal.ZERO;
        if (this.ubicacion == null) this.ubicacion = UbicacionArmazon.SALA_VENTA;
        if (this.tipoArmazon == null) this.tipoArmazon = TipoArmazon.OPTICO;
        if (this.materialArmazon == null) this.materialArmazon = MaterialArmazon.NO_ESPECIFICADO;
        if (this.activo == null) this.activo = true;
        if (this.stock == null) this.stock = 0;
        this.actualizadoEn = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        if (this.variante == null) this.variante = "";
        if (this.costo == null) this.costo = BigDecimal.ZERO;
        if (this.ubicacion == null) this.ubicacion = UbicacionArmazon.SALA_VENTA;
        if (this.tipoArmazon == null) this.tipoArmazon = TipoArmazon.OPTICO;
        if (this.materialArmazon == null) this.materialArmazon = MaterialArmazon.NO_ESPECIFICADO;
        this.actualizadoEn = Instant.now();
    }

    public Long getId() { return id; }
    public Long getMarcaId() { return marcaId; }
    public void setMarcaId(Long marcaId) { this.marcaId = marcaId; }
    public String getMarca() { return marca; }
    public void setMarca(String marca) { this.marca = marca; }
    public String getCodigoModelo() { return codigoModelo; }
    public void setCodigoModelo(String codigoModelo) { this.codigoModelo = codigoModelo; }
    public String getVariante() { return variante; }
    public void setVariante(String variante) { this.variante = variante != null ? variante : ""; }
    public BigDecimal getPrecio() { return precio; }
    public long getPrecioClp() { return precio != null ? precio.longValueExact() : 0L; }
    public void setPrecioClp(long precioClp) { this.precio = BigDecimal.valueOf(precioClp); }
    public BigDecimal getCosto() { return costo; }
    public long getCostoClp() { return costo != null ? costo.longValueExact() : 0L; }
    public void setCostoClp(long costoClp) { this.costo = BigDecimal.valueOf(costoClp); }
    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }
    public UbicacionArmazon getUbicacion() { return ubicacion != null ? ubicacion : UbicacionArmazon.SALA_VENTA; }
    public void setUbicacion(UbicacionArmazon ubicacion) {
        this.ubicacion = ubicacion != null ? ubicacion : UbicacionArmazon.SALA_VENTA;
    }
    public TipoArmazon getTipoArmazon() { return tipoArmazon != null ? tipoArmazon : TipoArmazon.OPTICO; }
    public void setTipoArmazon(TipoArmazon tipoArmazon) {
        this.tipoArmazon = tipoArmazon != null ? tipoArmazon : TipoArmazon.OPTICO;
    }
    public MaterialArmazon getMaterialArmazon() {
        return materialArmazon != null ? materialArmazon : MaterialArmazon.NO_ESPECIFICADO;
    }
    public void setMaterialArmazon(MaterialArmazon materialArmazon) {
        this.materialArmazon = materialArmazon != null ? materialArmazon : MaterialArmazon.NO_ESPECIFICADO;
    }
    public String getProveedor() { return proveedor; }
    public void setProveedor(String proveedor) { this.proveedor = proveedor; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Instant getActualizadoEn() { return actualizadoEn; }
    public void setActualizadoEn(Instant actualizadoEn) { this.actualizadoEn = actualizadoEn; }
}
