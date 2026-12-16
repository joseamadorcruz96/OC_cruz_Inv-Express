package com.opticacruz.inventario.config;

import com.opticacruz.inventario.armazon.Armazon;
import com.opticacruz.inventario.armazon.ArmazonRepository;
import com.opticacruz.inventario.armazon.MovimientoStock;
import com.opticacruz.inventario.armazon.MovimientoStockRepository;
import com.opticacruz.inventario.armazon.OrigenMovimiento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Semilla 100% FICTICIA para desarrollo local (activada solo bajo perfil 'dev').
 * Nunca contiene marcas reales con precios de proveedores ni datos de negocio reales.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final ArmazonRepository armazonRepository;
    private final MovimientoStockRepository movimientoStockRepository;

    public DevDataSeeder(
            ArmazonRepository armazonRepository,
            MovimientoStockRepository movimientoStockRepository
    ) {
        this.armazonRepository = armazonRepository;
        this.movimientoStockRepository = movimientoStockRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (armazonRepository.count() > 0) {
            return;
        }

        List<Armazon> demoArmazones = List.of(
                new Armazon("Solis", "SL-3025", "Negro Mate 54mm", 49990, 5, "Proveedor Demo Norte"),
                new Armazon("Solis", "SL-3025", "Dorado Clásico 52mm", 52990, 2, "Proveedor Demo Norte"),
                new Armazon("Nordik", "NK-204", "Carey Ámbar 50mm", 38990, 4, "Distribuidora Ficticia Sur"),
                new Armazon("Nordik", "NK-510", "Azul Marino 53mm", 42990, 1, "Distribuidora Ficticia Sur"),
                new Armazon("Aurelia", "AU-118", "Rosa Pastel 49mm", 59990, 3, "Importadora Ejemplo"),
                new Armazon("Aurelia", "AU-118", "Transparente Cristal 49mm", 59990, 0, "Importadora Ejemplo"),
                new Armazon("Vento", "VT-88", "Titanio Gris 55mm", 69990, 6, "Proveedor Demo Norte"),
                new Armazon("Lumina", "LM-401", "Café Habana 51mm", 34990, 1, "Distribuidora Ficticia Sur")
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
}
