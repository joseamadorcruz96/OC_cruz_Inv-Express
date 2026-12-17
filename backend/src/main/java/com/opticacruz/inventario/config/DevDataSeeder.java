package com.opticacruz.inventario.config;

import com.opticacruz.inventario.armazon.Armazon;
import com.opticacruz.inventario.armazon.ArmazonRepository;
import com.opticacruz.inventario.armazon.MovimientoStock;
import com.opticacruz.inventario.armazon.MovimientoStockRepository;
import com.opticacruz.inventario.armazon.OrigenMovimiento;
import com.opticacruz.inventario.armazon.UbicacionArmazon;
import com.opticacruz.inventario.cristal.BaseOptica;
import com.opticacruz.inventario.cristal.Cristal;
import com.opticacruz.inventario.cristal.CristalRepository;
import com.opticacruz.inventario.cristal.MaterialCristal;
import com.opticacruz.inventario.cristal.MovimientoCristal;
import com.opticacruz.inventario.cristal.MovimientoCristalRepository;
import com.opticacruz.inventario.marca.Marca;
import com.opticacruz.inventario.marca.MarcaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Semilla 100% FICTICIA para desarrollo local (activada solo bajo perfil 'dev').
 * Nunca contiene marcas reales con precios de proveedores ni datos de negocio reales.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final MarcaRepository marcaRepository;
    private final ArmazonRepository armazonRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final CristalRepository cristalRepository;
    private final MovimientoCristalRepository movimientoCristalRepository;

    public DevDataSeeder(
            MarcaRepository marcaRepository,
            ArmazonRepository armazonRepository,
            MovimientoStockRepository movimientoStockRepository,
            CristalRepository cristalRepository,
            MovimientoCristalRepository movimientoCristalRepository
    ) {
        this.marcaRepository = marcaRepository;
        this.armazonRepository = armazonRepository;
        this.movimientoStockRepository = movimientoStockRepository;
        this.cristalRepository = cristalRepository;
        this.movimientoCristalRepository = movimientoCristalRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Map<String, Marca> marcas = seedMarcas();
        seedArmazones(marcas);
        seedCristales(marcas);
    }

    private Map<String, Marca> seedMarcas() {
        Map<String, Marca> result = new LinkedHashMap<>();
        if (marcaRepository.count() > 0) {
            for (Marca m : marcaRepository.findByActivoTrueOrderByNombreAsc()) {
                result.put(m.getNombre(), m);
            }
            return result;
        }

        List<Marca> demoMarcas = List.of(
                new Marca("Solis", true, false, true),
                new Marca("Nordik", true, false, false),
                new Marca("Aurelia", true, false, false),
                new Marca("Vento", true, false, true),
                new Marca("Lumina", true, false, false),
                new Marca("OptiClear Demo", false, true, false),
                new Marca("LumenView Demo", false, true, false)
        );
        for (Marca saved : marcaRepository.saveAll(demoMarcas)) {
            result.put(saved.getNombre(), saved);
        }
        log.info("DevDataSeeder: {} marcas ficticias cargadas para pruebas locales.", result.size());
        return result;
    }

    private void seedArmazones(Map<String, Marca> marcas) {
        if (armazonRepository.count() > 0) {
            return;
        }

        Marca solis = requireMarca(marcas, "Solis");
        Marca nordik = requireMarca(marcas, "Nordik");
        Marca aurelia = requireMarca(marcas, "Aurelia");
        Marca vento = requireMarca(marcas, "Vento");
        Marca lumina = requireMarca(marcas, "Lumina");

        List<Armazon> demoArmazones = List.of(
                new Armazon(solis.getId(), solis.getNombre(), "SL-3025", "Negro Mate 54mm", 49990, 14500, 5, UbicacionArmazon.SALA_VENTA, "Proveedor Demo Norte"),
                new Armazon(solis.getId(), solis.getNombre(), "SL-3025", "Dorado Clásico 52mm", 52990, 15900, 2, UbicacionArmazon.SALA_VENTA, "Proveedor Demo Norte"),
                new Armazon(solis.getId(), solis.getNombre(), "SL-3025", "Negro Mate 54mm", 49990, 14500, 8, UbicacionArmazon.BODEGA, "Proveedor Demo Norte"),
                new Armazon(nordik.getId(), nordik.getNombre(), "NK-204", "Carey Ámbar 50mm", 38990, 11200, 4, UbicacionArmazon.SALA_VENTA, "Distribuidora Ficticia Sur"),
                new Armazon(nordik.getId(), nordik.getNombre(), "NK-510", "Azul Marino 53mm", 42990, 12800, 1, UbicacionArmazon.SALA_VENTA, "Distribuidora Ficticia Sur"),
                new Armazon(aurelia.getId(), aurelia.getNombre(), "AU-118", "Rosa Pastel 49mm", 59990, 18500, 3, UbicacionArmazon.SALA_VENTA, "Importadora Ejemplo"),
                new Armazon(aurelia.getId(), aurelia.getNombre(), "AU-118", "Transparente Cristal 49mm", 59990, 18500, 0, UbicacionArmazon.SALA_VENTA, "Importadora Ejemplo"),
                new Armazon(vento.getId(), vento.getNombre(), "VT-88", "Titanio Gris 55mm", 69990, 22400, 6, UbicacionArmazon.BODEGA, "Proveedor Demo Norte"),
                new Armazon(lumina.getId(), lumina.getNombre(), "LM-401", "Café Habana 51mm", 34990, 9800, 1, UbicacionArmazon.SALA_VENTA, "Distribuidora Ficticia Sur")
        );

        List<Armazon> saved = armazonRepository.saveAll(demoArmazones);
        for (Armazon a : saved) {
            if (a.getStock() > 0) {
                movimientoStockRepository.save(new MovimientoStock(
                        a,
                        "seed_dev",
                        a.getStock(),
                        a.getStock(),
                        OrigenMovimiento.CREACION,
                        "Carga ficticia inicial (perfil dev)"
                ));
            }
        }
        log.info("DevDataSeeder: {} armazones ficticios cargados para pruebas locales.", saved.size());
    }

    private void seedCristales(Map<String, Marca> marcas) {
        if (cristalRepository.count() > 0) {
            return;
        }

        Marca optiClear = marcas.get("OptiClear Demo");
        Marca lumenView = marcas.get("LumenView Demo");
        Long optiId = optiClear != null ? optiClear.getId() : null;
        Long lumenId = lumenView != null ? lumenView.getId() : null;

        List<Cristal> demoCristales = List.of(
                new Cristal(optiId, MaterialCristal.ORGANICO, new BigDecimal("1.56"), BaseOptica.BLANCO, List.of(), new BigDecimal("1.50"), new BigDecimal("0.00"), (short) 70, "Base Demo 1.56", 900, 9900L, 12),
                new Cristal(optiId, MaterialCristal.ORGANICO, new BigDecimal("1.56"), BaseOptica.BLANCO, List.of("AR"), new BigDecimal("-1.50"), new BigDecimal("0.00"), (short) 70, "Clear AR", 1400, 14900L, 8),
                new Cristal(optiId, MaterialCristal.ORGANICO, new BigDecimal("1.61"), BaseOptica.BLANCO, List.of("AR", "FILTRO_AZUL"), new BigDecimal("-2.00"), new BigDecimal("-1.00"), (short) 70, "BlueShield Demo", 3200, 29900L, 6),
                new Cristal(lumenId, MaterialCristal.ORGANICO, new BigDecimal("1.61"), BaseOptica.BLANCO, List.of("AR", "FILTRO_AZUL"), new BigDecimal("-3.00"), new BigDecimal("1.00"), (short) 70, "BluePlus Transpuesto", 3400, 31900L, 4),
                new Cristal(lumenId, MaterialCristal.ORGANICO, new BigDecimal("1.67"), BaseOptica.BLANCO, List.of("AR", "HIDROFOBICO"), new BigDecimal("-5.50"), new BigDecimal("-1.25"), (short) 72, "UltraSlim 1.67", 6800, 49900L, 4),
                new Cristal(lumenId, MaterialCristal.ORGANICO, new BigDecimal("1.74"), BaseOptica.BLANCO, List.of("AR"), new BigDecimal("-7.25"), new BigDecimal("-1.25"), (short) 75, "MaxThin 1.74", 11500, 69900L, 2),
                new Cristal(null, MaterialCristal.MINERAL, new BigDecimal("1.52"), BaseOptica.BLANCO, List.of(), new BigDecimal("0.00"), new BigDecimal("0.75"), (short) 65, "", 1100, 12900L, 6),
                new Cristal(null, MaterialCristal.MINERAL, new BigDecimal("1.52"), BaseOptica.FOTO_GRIS, List.of("AR"), new BigDecimal("-1.00"), new BigDecimal("0.00"), (short) 65, "FotoDemo Gris", 3500, 28900L, 2),
                new Cristal(optiId, MaterialCristal.POLICARBONATO, new BigDecimal("1.59"), BaseOptica.BLANCO, List.of("AR", "FILTRO_AZUL", "UV"), new BigDecimal("-1.25"), new BigDecimal("-0.50"), (short) 70, "ImpactBlue Demo", 2900, 26900L, 10),
                new Cristal(optiId, MaterialCristal.POLICARBONATO, new BigDecimal("1.59"), BaseOptica.FOTO_GRIS, List.of("AR", "FILTRO_AZUL"), new BigDecimal("0.00"), new BigDecimal("0.00"), (short) 70, "Neutro Poly Foto", 4800, 38900L, 4),
                new Cristal(lumenId, MaterialCristal.TRIVEX, new BigDecimal("1.53"), BaseOptica.SOLAR, List.of("POLARIZADO", "UV"), new BigDecimal("0.00"), new BigDecimal("0.00"), (short) 72, "SunDrive Polar", 5500, 42900L, 0),
                new Cristal(null, MaterialCristal.ORGANICO, new BigDecimal("1.56"), BaseOptica.FOTO_CAFE, List.of("AR"), new BigDecimal("2.00"), new BigDecimal("-0.50"), (short) 70, "FotoCafé Demo", 2700, 24900L, 2)
        );

        List<Cristal> saved = cristalRepository.saveAll(demoCristales);
        for (Cristal c : saved) {
            if (c.getStock() > 0) {
                movimientoCristalRepository.save(new MovimientoCristal(
                        c,
                        "seed_dev",
                        c.getStock(),
                        c.getStock(),
                        OrigenMovimiento.CREACION,
                        "Carga ficticia inicial de cristales (perfil dev)"
                ));
            }
        }
        log.info("DevDataSeeder: {} cristales ficticios cargados para pruebas locales.", saved.size());
    }

    private Marca requireMarca(Map<String, Marca> marcas, String nombre) {
        Marca m = marcas.get(nombre);
        if (m != null) {
            return m;
        }
        return marcaRepository.save(new Marca(nombre, true, false, false));
    }
}
