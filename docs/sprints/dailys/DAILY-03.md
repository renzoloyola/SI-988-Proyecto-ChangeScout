**UNIVERSIDAD PRIVADA DE TACNA**

**FACULTAD DE INGENIERÍA**

**ESCUELA DE INGENIERÍA DE SISTEMAS**

**TALLER**

# INFORME DE DAILY 03

Continuidad funcional: productos y costos de importación

**CURSO:** SI-988 - Soluciones Móviles II

**INTEGRANTE:** Loyola Vilca, Renzo Fernando - 2021072615

**DOCENTE:** DR. OSCAR JUAN JIMENEZ FLORES

TACNA - PERÚ

Seguimiento individual de ChangeScout. El Daily 01 estableció la base organizativa y documental; este informe continúa con la revisión de la aplicación existente. Las capturas del corte de GitHub se incorporarán en la sección 7.

# 1. Identificación

| Campo | Registro |
| --- | --- |
| Nombre de la aplicación | ChangeScout |
| Repositorio en GitHub | https://github.com/renzoloyola/SOLUCIONES_MOVILES_II_PROYECTO_LOYOLA |
| Tablero en GitHub Projects | https://github.com/users/renzoloyola/projects/1 |
| Grupo N.º | 7 |
| Sprint N.º | Por confirmar en GitHub Projects antes de publicar. |
| Semanas del sprint | Cortes de seguimiento: 15 y 16 de octubre de 2026. Duración del sprint pendiente de confirmar. |
| Sprint Goal | Continuar la preparación técnica de ChangeScout a partir de la base organizativa y documental del Daily 01, revisando arquitectura, navegación y reglas de negocio para planificar incrementos verificables. Objetivo de continuidad propuesto. |
| Semana del curso | 03 (referencia de la actividad U1.S2 / U1.S3). |
| Daily N.º | 03 |

# 2. Equipo y roles

| Integrante | Rol en el Daily |
| --- | --- |
| Loyola Vilca, Renzo Fernando - 2021072615 | Desarrollo, documentación y seguimiento. Trabajo individual confirmado por el integrante. |

# 3. Datos de la sesión

| Dato | Registro |
| --- | --- |
| Fecha | 16 de octubre de 2026 |
| Hora de inicio y de fin | Pendiente de indicar. |
| Lugar o canal | Pendiente de indicar. |
| Convocados | 1: Loyola Vilca, Renzo Fernando. |
| Presentes | Loyola Vilca, Renzo Fernando; trabajo individual. |
| Ausentes y motivo | No aplica: trabajo individual. |

# 4. Registro del daily

| Integrante | Qué realizó | ¿Algo lo bloquea? |
| --- | --- | --- |
| Loyola Vilca, Renzo Fernando | A partir de la revisión técnica del Daily 02, se examinó el modelo de producto y las reglas de costo de importación. Se identificaron las validaciones de nombre, consulta de competencia, cantidad y margen objetivo. Se revisó la suma de FOB, flete, seguro, aranceles y otros cargos, la conversión USD/PEN y el cálculo del margen y precio sugerido. Se identificaron pruebas unitarias existentes y se preparó una lista de verificación para su ejecución posterior. | La base Android se conserva en una carpeta distinta del repositorio académico. Falta incorporar su trazabilidad mediante Issues, commits y evidencias. |

## Detalle del avance

| Aspecto revisado | Resultado y siguiente acción |
| --- | --- |
| Datos del producto | Nombre y consulta no vacíos; cantidad mayor a cero; margen entre 0 y 100. Verificar casos de entrada inválida. |
| Costo de importación | FOB + flete + seguro + aranceles + otros cargos. Convertir a soles con el tipo de cambio de venta. |
| Margen y precio | Margen sobre precio de venta; precio sugerido según margen objetivo. Contrastar resultados con casos controlados. |
| Pruebas identificadas | 125 USD x 3.75 = 468.75 PEN; venta de 600 PEN implica 21.875% de margen. Son casos del código de prueba existente; ejecución pendiente. |

**Próximo trabajo:** Ejecutar las pruebas del módulo, verificar el formulario y registrar resultados y cambios en Issues y commits.

# 5. Estado del tablero al cerrar la sesión

| Columna | Historias | Límite WIP | ¿Se respeta? |
| --- | --- | --- | --- |
| Sprint Backlog | Completar con captura del corte. | No aplica | No aplica |
| En progreso | Completar con captura del corte. | 2 (referencia Daily 01) | Validar con captura |
| En revisión | Completar con captura del corte. | 2 (referencia Daily 01) | Validar con captura |
| En pruebas | Completar con captura del corte. | 2 (referencia Daily 01) | Validar con captura |
| Listo | Completar con captura del corte. | No aplica | No aplica |

# 6. Impedimentos

| Id | Impedimento | Quién lo levanta | Quién lo remueve | Estado | Fecha de cierre |
| --- | --- | --- | --- | --- | --- |
| SEG-01 | Revisión técnica local sin trazabilidad nueva en el repositorio académico. | Renzo Loyola | Renzo Loyola | Pendiente | Por registrar |
| SEG-02 | Falta el corte del tablero que respalde el estado de las historias. | Renzo Loyola | Renzo Loyola | Pendiente | Por registrar |

# 7. Evidencia

Incorporar las capturas de GitHub correspondientes a este Daily y completar con ellas la sección 5. La evidencia debe mostrar el tablero y los archivos, Issues o commits que respalden el avance descrito.

Antecedente: el Daily 01 del 11/09/2026 registró el inicio del Sprint 1, la integración del PR #1 y nueve elementos en Listo. Los Daily 02 y 03 continúan ese trabajo con la revisión de la base Android y de sus reglas de negocio. Los nueve elementos corresponden al corte anterior; el estado de este informe se completará con su propia captura.

Archivos revisados en la base Android local: domain/model/ProductoImportado.kt, domain/rules/CalculadoraLandedCost.kt. La incorporación de estos archivos al repositorio académico y la ejecución de pruebas quedan como siguientes tareas. Los enlaces siguientes corresponden a antecedentes documentales del proyecto.

- [docs/producto/VALIDACION.md](https://github.com/renzoloyola/SOLUCIONES_MOVILES_II_PROYECTO_LOYOLA/blob/13fa283/docs/producto/VALIDACION.md)

- [docs/equipo/ACUERDOS.md](https://github.com/renzoloyola/SOLUCIONES_MOVILES_II_PROYECTO_LOYOLA/blob/13fa283/docs/equipo/ACUERDOS.md)

- [docs/equipo/EQUIPO.md](https://github.com/renzoloyola/SOLUCIONES_MOVILES_II_PROYECTO_LOYOLA/blob/13fa283/docs/equipo/EQUIPO.md)

- [docs/entorno/ENTORNO.md](https://github.com/renzoloyola/SOLUCIONES_MOVILES_II_PROYECTO_LOYOLA/blob/13fa283/docs/entorno/ENTORNO.md)

- [docs/evidencias/S01/README.md](https://github.com/renzoloyola/SOLUCIONES_MOVILES_II_PROYECTO_LOYOLA/blob/13fa283/docs/evidencias/S01/README.md)

**Siguiente paso propuesto:** Ejecutar las pruebas del módulo, verificar el formulario y registrar resultados y cambios en Issues y commits.

## Capturas por incorporar

- Figura 1: tablero al cierre del Daily 03.
- Figura 2: Issue, commit o archivo que respalde la revisión técnica.
- Registrar fecha del corte y referencia del elemento.

# 8. Rúbrica

Se conserva la rúbrica del modelo del curso. Evaluación y puntaje: a cargo del docente.

| Criterio | 4 - Logrado | 2 - En proceso | 0 - Insuficiente |
| --- | --- | --- | --- |
| Trazabilidad al tablero | Lo registrado en la sección 4 se puede rastrear en el tablero o en el repositorio, y el estado de la sección 5 coincide con lo declarado | Hay rastro de la mayoría, o el tablero difiere en algún punto | Avances sin rastro, o el tablero contradice al informe |
| Aporte individual verificable | Se distingue qué hizo cada integrante presente y se puede comprobar en el repositorio | Están todos, pero el aporte de alguno no se puede verificar | El registro es del equipo en bloque, sin distinguir a nadie |
| Impedimentos con cierre | Cada impedimento lleva responsable, estado y fecha, y los cerrados dicen cómo se removieron | Registrados sin responsable o sin fecha | Ninguno registrado en una sesión que evidentemente los tuvo |
| Honestidad del registro | Las ausencias con su motivo y lo que no se logró están escritos tal como ocurrieron | Se registran unas y se omiten otras | Declara una sesión que el tablero y el repositorio no respaldan |
| Formato y evidencia | Carátula completa, secciones llenas y direcciones que abren | Alguna sección vacía o algún enlace roto | Entregado con las tablas vacías |

18-20: Destacado. 14-17: Logrado. 6-13: En proceso. 0-5: Insuficiente.
