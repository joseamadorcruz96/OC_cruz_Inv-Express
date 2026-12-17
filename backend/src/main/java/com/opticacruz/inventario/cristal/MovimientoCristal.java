package com.opticacruz.inventario.cristal;

import com.opticacruz.inventario.armazon.OrigenMovimiento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "movimientos_cristales")
public class MovimientoCristal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cristal_id", nullable = false)
    private Cristal cristal;

    @Column(nullable = false, length = 50)
    private String usuario;

    @Column(nullable = false)
    private Integer delta;

    @Column(name = "stock_resultante", nullable = false)
    private Integer stockResultante;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrigenMovimiento origen;

    @Column(length = 200)
    private String nota;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    protected MovimientoCristal() {
    }

    public MovimientoCristal(
            Cristal cristal,
            String usuario,
            int delta,
            int stockResultante,
            OrigenMovimiento origen,
            String nota
    ) {
        this.cristal = cristal;
        this.usuario = usuario;
        this.delta = delta;
        this.stockResultante = stockResultante;
        this.origen = origen;
        this.nota = nota;
        this.creadoEn = Instant.now();
    }

    @PrePersist
    void onCreate() {
        if (this.creadoEn == null) {
            this.creadoEn = Instant.now();
        }
    }

    public Long getId() { return id; }
    public Cristal getCristal() { return cristal; }
    public String getUsuario() { return usuario; }
    public Integer getDelta() { return delta; }
    public Integer getStockResultante() { return stockResultante; }
    public OrigenMovimiento getOrigen() { return origen; }
    public String getNota() { return nota; }
    public Instant getCreadoEn() { return creadoEn; }
}
