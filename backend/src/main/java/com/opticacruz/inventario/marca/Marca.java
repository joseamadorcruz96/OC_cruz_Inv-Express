package com.opticacruz.inventario.marca;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "marcas")
public class Marca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(name = "aplica_armazones", nullable = false)
    private Boolean aplicaArmazones = true;

    @Column(name = "aplica_cristales", nullable = false)
    private Boolean aplicaCristales = false;

    @Column(name = "aplica_sol", nullable = false)
    private Boolean aplicaSol = false;

    @Column(nullable = false)
    private Boolean activo = true;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    protected Marca() {
    }

    public Marca(String nombre, boolean aplicaArmazones, boolean aplicaCristales, boolean aplicaSol) {
        this.nombre = nombre;
        this.aplicaArmazones = aplicaArmazones;
        this.aplicaCristales = aplicaCristales;
        this.aplicaSol = aplicaSol;
        this.activo = true;
        this.creadoEn = Instant.now();
    }

    @PrePersist
    void onCreate() {
        if (this.creadoEn == null) {
            this.creadoEn = Instant.now();
        }
        if (this.activo == null) {
            this.activo = true;
        }
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public Boolean getAplicaArmazones() { return aplicaArmazones; }
    public void setAplicaArmazones(Boolean aplicaArmazones) { this.aplicaArmazones = aplicaArmazones; }
    public Boolean getAplicaCristales() { return aplicaCristales; }
    public void setAplicaCristales(Boolean aplicaCristales) { this.aplicaCristales = aplicaCristales; }
    public Boolean getAplicaSol() { return aplicaSol; }
    public void setAplicaSol(Boolean aplicaSol) { this.aplicaSol = aplicaSol; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }
    public Instant getCreadoEn() { return creadoEn; }
}
