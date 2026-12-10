# Contribuir a EscudoCaller

¡Gracias por tu interés en mejorar **EscudoCaller**! Este proyecto es de código abierto, pero todos los cambios pasan por revisión y aprobación del mantenedor (`@markus80004`) antes de integrarse en `main`.

## Cómo proponer cambios

1. Haz un **Fork** de este repositorio.
2. Crea una rama descriptiva desde `main`:
   ```bash
   git checkout -b feat/mi-mejora
   ```
3. Realiza tus cambios y verifica que las pruebas unitarias y la compilación pasen:
   ```bash
   ./gradlew testDebugUnitTest assembleRelease
   ```
4. Sube tu rama a tu fork y abre un **Pull Request** hacia `main` explicando qué problema resuelve tu cambio.
5. Espera la revisión y aprobación de `@markus80004`.

## Reglas básicas

- No subas archivos personales ni secretos (`local.properties`, keystores `.jks`, etc.).
- Mantén el código limpio y agrega pruebas unitarias cuando modifiques la lógica de clasificación o bloqueo.
