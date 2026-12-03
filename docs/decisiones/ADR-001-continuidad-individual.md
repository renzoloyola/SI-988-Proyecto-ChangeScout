# ADR-001: continuidad individual y base integrada

Fecha: 2026-10-25. Estado: implementado localmente; publicación pendiente.

## Contexto

El código Android/Ktor y la documentación de Móviles II estaban en repositorios separados. La carpeta Android contenía cambios locales previos de demo, expo y autenticación. La VPS original dejó de estar disponible y el responsable continuará individualmente usando Azure for Students.

## Decisión

Conservar la carpeta Android abierta en VS Code como base de desarrollo. Integrar mediante merge el historial `develop` académico con el historial de la aplicación. Conservar los borradores académicos locales sin inventar su contenido pendiente. Mantener la carpeta académica anterior como referencia; no sobrescribirla ni eliminarla.

Preparar un contenedor del backend independiente del SDK Android y una plantilla Azure Container Apps con autenticación Supabase, secretos externos y una réplica máxima. No crear recursos ni publicar imágenes antes de disponer de claves, revisar presupuesto y validar el destino.

Mantener Room local y agregar una migración aditiva. Separar identidad de la ficha de identidad del mercado para invalidar lecturas al editar costos sin perder comparabilidad de precios de la misma búsqueda. No atribuir automáticamente los registros históricos `sin_sesion` a una cuenta: su propiedad requiere una decisión explícita y un procedimiento de recuperación.

## Consecuencias

- Ambos historiales y la autoría previa permanecen consultables.
- Se conserva la carpeta de trabajo actual del editor y los cambios locales previos.
- La documentación describe la continuidad individual y distingue pendientes de resultados comprobados.
- La sincronización y respaldo remoto de inventario, recuperación de contraseña y revocación remota de sesiones quedan como incrementos posteriores.
- La plantilla Azure requiere validar disponibilidad, cuotas, secretos, imagen y consumo antes de una publicación real.
