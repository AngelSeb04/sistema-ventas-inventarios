# Datos sintéticos de demostración

La demo representa una tienda ficticia de equipos tecnológicos y accesorios informáticos. Incluye seis categorías (periféricos, monitores, almacenamiento, audio, redes y conectividad, y accesorios), 60 productos, cinco cuentas y 300 ventas de los últimos 90 días según la hora de Lima. Los precios se expresan en PEN y las cuentas son alias sin datos personales.

Hay productos activos, desactivados, con stock suficiente, bajo y agotado. El inventario incluye entradas, ajustes de ambos signos y una salida por cada línea vendida. Hay ventas individuales y de varios productos, cinco ventas del día y actividad de los cuatro vendedores. Algunos precios vigentes cambian al finalizar la carga, de modo que el detalle conserva los precios cobrados.

## Preparar PostgreSQL

Abre `psql` con una cuenta administradora en tu servidor PostgreSQL local y ejecuta estas instrucciones una sola vez. Elige para este rol una contraseña exclusiva de la demo. `\password` la solicita sin escribirla en el comando.

```text
CREATE ROLE ventas_demo LOGIN;
\password ventas_demo
CREATE DATABASE ventas_inventarios_demo OWNER ventas_demo;
```

El cargador exige ese nombre de base y una conexión a `localhost` o `127.0.0.1`. Usa las variables `DEMO_DB_*` y deja intacto el archivo `backend/.env`. Antes de aplicar Flyway comprueba que las tablas de la aplicación estén vacías y que la base no contenga esquemas, tablas ni vistas ajenos. Tras aplicar las migraciones existentes, toma bloqueos y comprueba de nuevo que las tablas estén vacías. Cualquier fallo de integridad revierte las inserciones. Si repites el comando en una base con datos, se rechaza la carga y se conservan las filas existentes. Para regenerar con otras fechas, prepara una base demo vacía con el nombre requerido en otra instancia local.

## Generar y abrir la aplicación en Windows

1. Abre una terminal de PowerShell en `backend/`. Compila el JAR y configura las variables para la carga. Usa contraseñas sintéticas distintas para ADMIN y VENDEDOR de al menos 12 caracteres y hasta 72 bytes UTF-8. Los cuatro vendedores comparten la contraseña de vendedor en la demo y cada cuenta tiene su propio hash BCrypt.

   ```powershell
   .\mvnw.cmd package
   $env:DEMO_DB_URL = 'jdbc:postgresql://127.0.0.1:5432/ventas_inventarios_demo'
   $env:DEMO_DB_USER = 'ventas_demo'
   $env:DEMO_DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Contraseña PostgreSQL de la demo' -AsSecureString)).Password
   $env:DEMO_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Contraseña de demo.admin' -AsSecureString)).Password
   $env:DEMO_SELLER_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Contraseña de los vendedores demo' -AsSecureString)).Password
   java '-Dloader.main=com.angelseb.ventasinventarios.demo.DemoLoader' -cp target/ventas-inventarios-0.1.0-exec.jar org.springframework.boot.loader.launch.PropertiesLauncher --load-demo
   ```

   Continúa cuando el comando informe que la demo se cargó. El cargador se ejecuta como comando independiente y las migraciones de Flyway se limitan al esquema. Los datos históricos se escriben en una sola transacción, con comprobación de los saldos acumulados en orden cronológico, los importes de cabecera y línea, y la correspondencia exacta entre la línea vendida y su salida.

2. En la misma terminal, apunta Spring Boot a la base demo y arranca el backend en el puerto `8081`. Mantén desactivado el bootstrap de ADMIN. Las variables de esta terminal prevalecen sobre `backend/.env`.

   ```powershell
   $env:DB_URL = $env:DEMO_DB_URL
   $env:DB_USER = $env:DEMO_DB_USER
   $env:DB_PASSWORD = $env:DEMO_DB_PASSWORD
   $env:BOOTSTRAP_ADMIN_ENABLED = 'false'
   $env:SERVER_ADDRESS = '127.0.0.1'
   $env:SERVER_PORT = '8081'
   Remove-Item Env:DEMO_ADMIN_PASSWORD,Env:DEMO_SELLER_PASSWORD,Env:DEMO_DB_PASSWORD
   java -jar target/ventas-inventarios-0.1.0-exec.jar
   ```

3. En otra terminal, desde `frontend/`, dirige el proxy de Vite al backend de la demo.

   ```powershell
   npm.cmd ci
   $env:BACKEND_URL = 'http://127.0.0.1:8081'
   npm.cmd run dev -- --host 127.0.0.1 --port 5174 --strictPort
   ```

4. Abre [la demo](http://127.0.0.1:5174/). Entra como `demo.admin` para ver las ventas generales o como `demo.vendedor1`, `demo.vendedor2`, `demo.vendedor3` o `demo.vendedor4` para ver las ventas propias. Usa la contraseña que elegiste para cada rol. Al terminar, detén ambos procesos con `Ctrl+C` y cierra las terminales.

## Reproducibilidad

`DEMO_SEED` acepta un entero de 64 bits y por defecto usa `20261207`. El corte temporal corresponde al instante de la ejecución por defecto. Para reproducir también las fechas exactas en una base vacía, fija `DEMO_AS_OF` al instante UTC que informa la primera carga y usa la misma semilla. Los hashes BCrypt tienen sal aleatoria y los identificadores dependen de las secuencias de cada base. Conserva el corte automático para que el dashboard de la demo muestre ventas del día.
