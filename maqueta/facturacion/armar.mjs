/*
 * Arma public/facturacion.html a partir de la fuente de esta carpeta.
 *
 * La fuente se escribió para publicarse como artefacto, y el publicador la
 * envuelve por su cuenta en un documento con doctype, charset y la etiqueta
 * viewport. Servida tal cual desde public/ no pasa por ahí: sin viewport el
 * teléfono la maqueta a 980 px y la encoge, y sin doctype el navegador la
 * dibuja en modo antiguo. Aquí se le pone esa envoltura y nada más.
 *
 *   npm run maqueta:facturacion
 */
import { readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const aqui = (p) => fileURLToPath(new URL(p, import.meta.url));

const fuente = process.argv[2] ?? aqui("./facturacion-gaudi.html");
const destino = process.argv[3] ?? aqui("../../public/facturacion.html");

let cuerpo = readFileSync(fuente, "utf8");

// El título vive dentro de la fuente; fuera del <head> el navegador lo acepta
// igual, pero puesto en su sitio es una cosa menos que explicar.
const m = cuerpo.match(/^\s*<title>([^<]*)<\/title>\s*\n/);
const titulo = m ? m[1] : "Facturación GAUDI";
if (m) cuerpo = cuerpo.slice(m[0].length);

const html = `<!doctype html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>${titulo}</title>
</head>
<body>
${cuerpo}
</body>
</html>
`;

writeFileSync(destino, html, "utf8");
console.log(`${destino}: ${html.length} bytes · título "${titulo}"`);
