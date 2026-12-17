// Utilidades de administración (se ejecutan dentro del contenedor):
//   node server/dist/cli.js usuario <nombre>   → crea el usuario o cambia su contraseña (la lee de la entrada)
//   node server/dist/cli.js hay-usuarios       → sale con 0 si existe algún usuario
import { createInterface } from "node:readline";
import { setUser, userCount } from "./auth.js";

const [cmd, name] = process.argv.slice(2);

async function readPassword(): Promise<string> {
  const rl = createInterface({ input: process.stdin, terminal: false });
  for await (const line of rl) return line;
  return "";
}

if (cmd === "usuario" && name) {
  const pw = (await readPassword()).replace(/\r?\n$/, "");
  if (pw.length < 8) {
    console.error("La contraseña debe tener al menos 8 caracteres");
    process.exit(1);
  }
  setUser(name, pw);
  console.log(`Usuario «${name}» guardado`);
} else if (cmd === "hay-usuarios") {
  process.exit(userCount() > 0 ? 0 : 1);
} else {
  console.error("Uso: cli.js usuario <nombre>  |  cli.js hay-usuarios");
  process.exit(2);
}
