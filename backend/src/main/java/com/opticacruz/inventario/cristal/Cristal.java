package com.opticacruz.inventario.cristal;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "cristales")
public class Cristal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "marca_id")
    private Long marcaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaterialCristal material;

    @Column(precision = 4, scale = 2)
    private BigDecimal indice;

    @Enumerated(EnumType.STRING)
    @Column(name = "base_optica", nullable = false, length = 20)
    private BaseOptica baseOptica = BaseOptica.BLANCO;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "tratamientos", columnDefinition = "text[]", nullable = false)
    private String[] tratamientos = new String[0];

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal esfera;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal cilindro = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_optico", insertable = false, updatable = false, length = 12)
    private TipoOptico tipoOptico;

    @Column
    private Short diametro;

    @Column(name = "nombre_producto", nullable = false, length = 80)
    private String nombreProducto = "";

    @Column(nullable = false, precision = 10, scale = 0)
    private BigDecimal costo = BigDecimal.ZERO;

    @Column(name = "precio_venta", precision = 10, scale = 0)
    private BigDecimal precioVenta;

    @Column(nullable = false)
    private Integer stock = 0;

    @Column(nullable = false)
    private Boolean activo = true;

    @Version
    @Column(nullable = false)
    private Integer version = 0;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected Cristal() {
    }

    public Cristal(
            Long marcaId,
            MaterialCristal material,
            BigDecimal indice,
            BaseOptica baseOptica,
            List<String> tratamientos,
            BigDecimal esfera,
            BigDecimal cilindro,
            Short diametro,
            String nombreProducto,
            long costo,
            Long precioVenta,
            int stock
    ) {
        this.marcaId = marcaId;
        this.material = material;
        this.indice = indice != null ? indice.setScale(2, RoundingMode.HALF_UP) : null;
        this.baseOptica = baseOptica != null ? baseOptica : BaseOptica.BLANCO;
        setTratamientosList(tratamientos);
        this.esfera = esfera.setScale(2, RoundingMode.HALF_UP);
        this.cilindro = (cilindro != null ? cilindro : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        this.diametro = diametro;
        this.nombreProducto = nombreProducto != null ? nombreProducto : "";
        this.costo = BigDecimal.valueOf(costo);
        this.precioVenta = precioVenta != null ? BigDecimal.valueOf(precioVenta) : null;
        this.stock = stock;
        this.activo = true;
        this.actualizadoEn = Instant.now();
    }

    @PrePersist
    void onCreate() {
        if (this.baseOptica == null) {
            this.baseOptica = BaseOptica.BLANCO;
        }
        if (this.tratamientos == null) {
            this.tratamientos = new String[0];
        }
        if (this.cilindro == null) {
            this.cilindro = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        }
        if (this.nombreProducto == null) {
            this.nombreProducto = "";
        }
        if (this.costo == null) {
            this.costo = BigDecimal.ZERO;
        }
        if (this.stock == null) {
            this.stock = 0;
        }
        if (this.activo == null) {
            this.activo = true;
        }
        this.actualizadoEn = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        if (this.tratamientos == null) {
            this.tratamientos = new String[0];
        }
        if (this.nombreProducto == null) {
            this.nombreProducto = "";
        }
        this.actualizadoEn = Instant.now();
    }

    public TipoOptico getTipoOpticoEfectivo() {
        if (this.tipoOptico != null) {
            return this.tipoOptico;
        }
        BigDecimal cil = this.cilindro != null ? this.cilindro : BigDecimal.ZERO;
        BigDecimal esf = this.esfera != null ? this.esfera : BigDecimal.ZERO;
        if (cil.compareTo(BigDecimal.ZERO) == 0) {
            return TipoOptico.ESFERICO;
        }
        if (esf.compareTo(BigDecimal.ZERO) == 0) {
            return TipoOptico.CILINDRICO;
        }
        return TipoOptico.COMBINADO;
    }

    public List<String> getTratamientosList() {
        return tratamientos == null ? List.of() : Arrays.asList(tratamientos);
    }

    public void setTratamientosList(List<String> list) {
        this.tratamientos = list == null ? new String[0] : list.toArray(new String[0]);
    }

    public Long getId() { return id; }
    public Long getMarcaId() { return marcaId; }
    public void setMarcaId(Long marcaId) { this.marcaId = marcaId; }
    public MaterialCristal getMaterial() { return material; }
    public void setMaterial(MaterialCristal material) { this.material = material; }
    public BigDecimal getIndice() { return indice; }
    public void setIndice(BigDecimal indice) {
        this.indice = indice != null ? indice.setScale(2, RoundingMode.HALF_UP) : null;
    }
    public BaseOptica getBaseOptica() { return baseOptica != null ? baseOptica : BaseOptica.BLANCO; }
    public void setBaseOptica(BaseOptica baseOptica) {
        this.baseOptica = baseOptica != null ? baseOptica : BaseOptica.BLANCO;
    }
    public String[] getTratamientos() { return tratamientos; }
    public void setTratamientos(String[] tratamientos) {
        this.tratamientos = tratamientos != null ? tratamientos : new String[0];
    }
    public BigDecimal getEsfera() { return esfera; }
    public void setEsfera(BigDecimal esfera) {
        this.esfera = esfera != null ? esfera.setScale(2, RoundingMode.HALF_UP) : null;
    }
    public BigDecimal getCilindro() { return cilindro; }
    public void setCilindro(BigDecimal cilindro) {
        this.cilindro = (cilindro != null ? cilindro : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
    public TipoOptico getTipoOptico() { return tipoOptico; }
    public Short getDiametro() { return diametro; }
    public void setDiametro(Short diametro) { this.diametro = diametro; }
    public String getNombreProducto() { return nombreProducto; }
    public void setNombreProducto(String nombreProducto) {
        this.nombreProducto = nombreProducto != null ? nombreProducto : "";
    }
    public BigDecimal getCosto() { return costo; }
    public long getCostoClp() { return costo != null ? costo.longValueExact() : 0L; }
    public void setCostoClp(long costoClp) { this.costo = BigDecimal.valueOf(costoClp); }
    public BigDecimal getPrecioVenta() { return precioVenta; }
    public Long getPrecioVentaClp() { return precioVenta != null ? precioVenta.longValueExact() : null; }
    public void setPrecioVentaClp(Long precioVentaClp) {
        this.precioVenta = precioVentaClp != null ? BigDecimal.valueOf(precioVentaClp) : null;
    }
    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Instant getActualizadoEn() { return actualizadoEn; }
    public void setActualizadoEn(Instant actualizadoEn) { this.actualizadoEn = actualizadoEn; }
}
