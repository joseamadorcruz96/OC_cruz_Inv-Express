package com.opticacruz.inventario.edicion;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Entity
@Table(name = "borradores_edicion")
public class BorradorEdicion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AmbitoEdicion ambito;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "filtros_json", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> filtrosJson = new LinkedHashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "cambios_json", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> cambiosJson = new LinkedHashMap<>();

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected BorradorEdicion() {
    }

    public BorradorEdicion(
            String usuario,
            AmbitoEdicion ambito,
            Map<String, Object> filtrosJson,
            Map<String, Object> cambiosJson
    ) {
        this.usuario = usuario;
        this.ambito = ambito;
        this.filtrosJson = filtrosJson != null ? new LinkedHashMap<>(filtrosJson) : new LinkedHashMap<>();
        this.cambiosJson = cambiosJson != null ? new LinkedHashMap<>(cambiosJson) : new LinkedHashMap<>();
        this.actualizadoEn = Instant.now();
    }

    @PrePersist
    @PreUpdate
    void touch() {
        if (this.filtrosJson == null) this.filtrosJson = new LinkedHashMap<>();
        if (this.cambiosJson == null) this.cambiosJson = new LinkedHashMap<>();
        this.actualizadoEn = Instant.now();
    }

    public Long getId() { return id; }
    public String getUsuario() { return usuario; }
    public AmbitoEdicion getAmbito() { return ambito; }
    public Map<String, Object> getFiltrosJson() { return filtrosJson; }
    public void setFiltrosJson(Map<String, Object> filtrosJson) {
        this.filtrosJson = filtrosJson != null ? new LinkedHashMap<>(filtrosJson) : new LinkedHashMap<>();
    }
    public Map<String, Object> getCambiosJson() { return cambiosJson; }
    public void setCambiosJson(Map<String, Object> cambiosJson) {
        this.cambiosJson = cambiosJson != null ? new LinkedHashMap<>(cambiosJson) : new LinkedHashMap<>();
    }
    public Instant getActualizadoEn() { return actualizadoEn; }
    public void setActualizadoEn(Instant actualizadoEn) { this.actualizadoEn = actualizadoEn; }
}
