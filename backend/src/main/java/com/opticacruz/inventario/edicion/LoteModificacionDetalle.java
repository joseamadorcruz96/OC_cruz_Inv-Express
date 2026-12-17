package com.opticacruz.inventario.edicion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.LinkedHashMap;
import java.util.Map;

@Entity
@Table(name = "lotes_modificacion_detalle")
public class LoteModificacionDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lote_id", nullable = false)
    private LoteModificacion lote;

    @Column(name = "entidad_id", nullable = false)
    private Long entidadId;

    @Column(nullable = false, length = 180)
    private String etiqueta;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "estado_anterior", columnDefinition = "jsonb")
    private Map<String, Object> estadoAnterior;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "estado_posterior", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> estadoPosterior = new LinkedHashMap<>();

    @Column(name = "delta_stock", nullable = false)
    private Integer deltaStock;

    @Column(name = "stock_anterior", nullable = false)
    private Integer stockAnterior;

    @Column(name = "stock_resultante", nullable = false)
    private Integer stockResultante;

    protected LoteModificacionDetalle() {
    }

    public LoteModificacionDetalle(
            LoteModificacion lote,
            Long entidadId,
            String etiqueta,
            Map<String, Object> estadoAnterior,
            Map<String, Object> estadoPosterior,
            int deltaStock,
            int stockAnterior,
            int stockResultante
    ) {
        this.lote = lote;
        this.entidadId = entidadId;
        this.etiqueta = etiqueta;
        this.estadoAnterior = estadoAnterior != null ? new LinkedHashMap<>(estadoAnterior) : null;
        this.estadoPosterior = estadoPosterior != null ? new LinkedHashMap<>(estadoPosterior) : new LinkedHashMap<>();
        this.deltaStock = deltaStock;
        this.stockAnterior = stockAnterior;
        this.stockResultante = stockResultante;
    }

    public Long getId() { return id; }
    public LoteModificacion getLote() { return lote; }
    public Long getEntidadId() { return entidadId; }
    public String getEtiqueta() { return etiqueta; }
    public Map<String, Object> getEstadoAnterior() { return estadoAnterior; }
    public Map<String, Object> getEstadoPosterior() { return estadoPosterior; }
    public Integer getDeltaStock() { return deltaStock; }
    public Integer getStockAnterior() { return stockAnterior; }
    public Integer getStockResultante() { return stockResultante; }
}
