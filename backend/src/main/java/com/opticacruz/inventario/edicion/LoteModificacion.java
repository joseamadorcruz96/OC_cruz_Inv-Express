package com.opticacruz.inventario.edicion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Entity
@Table(name = "lotes_modificacion")
public class LoteModificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AmbitoEdicion ambito;

    @Column(nullable = false, length = 50)
    private String usuario;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "filtros_aplicados", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> filtrosAplicados = new LinkedHashMap<>();

    @Column(name = "total_items_modificados", nullable = false)
    private Integer totalItemsModificados;

    @Column(name = "delta_neto", nullable = false)
    private Integer deltaNeto;

    @Column(nullable = false)
    private Boolean revertido = false;

    @Column(name = "revertido_en")
    private Instant revertidoEn;

    @Column(name = "revertido_por", length = 50)
    private String revertidoPor;

    @Column(length = 250)
    private String nota;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    protected LoteModificacion() {
    }

    public LoteModificacion(
            AmbitoEdicion ambito,
            String usuario,
            Map<String, Object> filtrosAplicados,
            int totalItemsModificados,
            int deltaNeto,
            String nota
    ) {
        this.ambito = ambito;
        this.usuario = usuario;
        this.filtrosAplicados = filtrosAplicados != null ? new LinkedHashMap<>(filtrosAplicados) : new LinkedHashMap<>();
        this.totalItemsModificados = totalItemsModificados;
        this.deltaNeto = deltaNeto;
        this.revertido = false;
        this.nota = nota;
        this.creadoEn = Instant.now();
    }

    @PrePersist
    void onCreate() {
        if (this.filtrosAplicados == null) this.filtrosAplicados = new LinkedHashMap<>();
        if (this.revertido == null) this.revertido = false;
        if (this.creadoEn == null) this.creadoEn = Instant.now();
    }

    public Long getId() { return id; }
    public AmbitoEdicion getAmbito() { return ambito; }
    public String getUsuario() { return usuario; }
    public Map<String, Object> getFiltrosAplicados() { return filtrosAplicados; }
    public Integer getTotalItemsModificados() { return totalItemsModificados; }
    public Integer getDeltaNeto() { return deltaNeto; }
    public Boolean getRevertido() { return revertido; }
    public void setRevertido(Boolean revertido) { this.revertido = revertido; }
    public Instant getRevertidoEn() { return revertidoEn; }
    public void setRevertidoEn(Instant revertidoEn) { this.revertidoEn = revertidoEn; }
    public String getRevertidoPor() { return revertidoPor; }
    public void setRevertidoPor(String revertidoPor) { this.revertidoPor = revertidoPor; }
    public String getNota() { return nota; }
    public Instant getCreadoEn() { return creadoEn; }
}
