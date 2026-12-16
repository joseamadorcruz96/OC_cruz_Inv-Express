package com.opticacruz.inventario.armazon;

import java.time.Instant;
import java.util.List;

public record SyncResponse(
        Instant servidorTimestamp,
        List<ArmazonDTO> items
) {}
