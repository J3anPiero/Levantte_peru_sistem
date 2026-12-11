/*
 * Prueba el reconocimiento de números dictados sin abrir el navegador: extrae
 * el bloque del dictado tal como está en la maqueta y lo evalúa.
 *
 *   npm run maqueta:facturacion:prueba
 */
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const html = readFileSync(fileURLToPath(new URL("./facturacion-gaudi.html", import.meta.url)), "utf8");
const js = html.slice(html.indexOf("<script>") + 8, html.lastIndexOf("</script>"));

const ini = js.indexOf("  const D_UNI");
const fin = js.indexOf("const rucValido");
if (ini < 0 || fin < 0) {
  console.error("No encuentro el bloque del dictado en la maqueta.");
  process.exit(1);
}
const corte = js.slice(ini, js.indexOf("\n", fin) + 1);
const { digitosDictados, rucValido } =
  new Function(corte + "\n return { digitosDictados, rucValido };")();

const casos = [
  // [lo que dice el cajero, lo que debe quedar]
  ["veinte quinientos doce trescientos cuarenta y cinco seis setenta y uno", "20512345671"],
  ["veinte cincuenta y uno veintitrés cuarenta y cinco sesenta y siete uno", "20512345671"],
  ["dos cero cinco uno dos tres cuatro cinco seis siete uno", "20512345671"],
  ["20512345671", "20512345671"],
  ["20 512 345 671", "20512345671"],
  ["dos cero seis cero uno dos tres cuatro cinco seis cinco", "20601234565"],
  ["veinte seiscientos cuatro cuatrocientos diecisiete setecientos ochenta y cuatro", "20604417784"],
  ["cuarenta y cuatro ochocientos setenta y uno doscientos tres", "44871203"],
  ["setenta cuatrocientos doce ochocientos ochenta y cinco", "70412885"],
  ["es el ruc veinte quinientos doce trescientos cuarenta y cinco seis setenta y uno.", "20512345671"],
  // cómo suele transcribir Chrome los números largos en español
  ["veinte mil quinientos doce trescientos cuarenta y cinco seis setenta y uno", "20512345671"],
  ["veinte mil quinientos doce", "20512"],
  ["cuarenta y cinco mil seiscientos setenta y ocho", "45678"],
  ["mil quinientos", "1500"],
  ["doscientos mil", "200000"],
  ["veinte millones quinientos mil", "20500000"],
  ["cero cero nueve", "009"],
  ["", ""],
];

let mal = 0;
for (const [dicho, espera] of casos) {
  const dio = digitosDictados(dicho);
  const bien = dio === espera;
  if (!bien) mal++;
  console.log(`${bien ? "ok  " : "MAL "} "${dicho}"\n     -> ${dio}${bien ? "" : "   (esperaba " + espera + ")"}`);
}

console.log("\n--- dígito verificador ---");
const rucs = [
  ["20131312955", true],  // el RUC de la propia SUNAT
  ["20512345671", true], ["20604417784", true], ["20451122330", true],
  ["20338899000", true],  ["20557788990", true], ["20601234565", true],
  ["20602811442", true],  ["20459336720", true], ["20100277663", true],
  ["20604550191", true],  ["10425188939", true], ["20607122807", true],
  ["20512345678", false], // el que tenía la maqueta antes
  ["30512345671", false], // prefijo que SUNAT no emite
  ["2051234567", false],  // le falta un dígito
];
for (const [r, esp] of rucs) {
  const dio = rucValido(r);
  if (dio !== esp) { mal++; console.log(`MAL  ${r} -> ${dio}, esperaba ${esp}`); }
  else console.log(`ok   ${r} -> ${dio ? "válido" : "rechazado"}`);
}

console.log(mal === 0 ? "\nTODO BIEN" : `\n${mal} FALLOS`);
process.exit(mal === 0 ? 0 : 1);
