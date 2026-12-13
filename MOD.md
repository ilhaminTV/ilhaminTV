# Web Swing (Fabric 1.21.1)

Columpio con telarañas tipo Spider-Man: físicas de péndulo, inercia real y cámara cinemática.

> Estado: el código **todavía no se ha compilado ni probado dentro de Minecraft**.
> Las físicas sí se han probado con un simulador (`tools/SimuladorFisicas.java`).

## Obtener el .jar

### Opción A: GitHub (no hay que instalar nada)
1. Crea un repositorio nuevo en github.com.
2. Descomprime el zip y sube **el contenido** de la carpeta `webswing` (Add file → Upload files).
3. La carpeta `.github` suele quedar oculta. Comprueba que existe en el repositorio; si no,
   crea el archivo `.github/workflows/build.yml` (Add file → Create new file) y pega su contenido.
4. Pestaña **Actions** → "Compilar mod" → cuando salga en verde, descarga `webswing-jar`.

Si sale en rojo, copia el error del paso `gradle build` y pásamelo para corregirlo.

### Opción B: en un PC
Con JDK 25 (el mismo que usa la plantilla oficial de Fabric): `./gradlew build`
(en Windows `gradlew.bat build`). El .jar queda en `build/libs/` (usa el que NO termina en `-sources`).

## Instalar
Fabric Loader para 1.21.1 + Fabric API + el .jar en la carpeta `mods`.

## Cómo se juega
Fabrica los **Lanzatelarañas** (o búscalos en el creativo, pestaña de herramientas):

    hilo      ·        hilo
    hierro    redstone hierro
    hierro    ·        hierro

| Acción | Control |
|---|---|
| Disparar telaraña y columpiarte | Mantener clic derecho |
| Soltar conservando la inercia | Dejar de pulsar |
| Soltar con salto e impulso | Saltar mientras cuelgas |
| Impulsarte / frenar | W / S |
| Girar el arco | A / D y el ratón |
| Recoger telaraña (más rápido, arco más cerrado) | Agacharte mientras cuelgas |
| Tirón directo a un punto | Agachado + clic derecho, o R |

**Consejo:** suelta cuando vayas subiendo y vuelve a disparar al empezar a caer.

**Necesitas bloques a los que engancharte.** Pruébalo entre montañas, bosques altos o torres
(6 bloques o más por encima de ti). En un mundo plano vacío no hay dónde pegar la telaraña.

## Ajustes
`config/webswing.properties` (se crea al abrir el juego): `cameraRoll`, `cameraFov`,
`cameraMotion`, `autoTurn`, `speedLines`, `bodyTilt`. 0 apaga, 1 normal, 2 máximo.
Si la cámara te marea, baja `cameraRoll` y `autoTurn` a 0.

## Notas
- Con los lanzadores en la mano no recibes daño por caída.
- En un servidor dedicado: instala el mod en servidor y cliente, y pon `allow-flight=true`
  en `server.properties` para que no expulse a quien se columpia.
- En creativo, pulsar salto dos veces activa el vuelo y cancela el columpio.
