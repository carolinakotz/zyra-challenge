// "2026-11-30" -> "30/11/2026"
// monta o texto direto da string, sem new Date(): "2026-11-30" seria lido como meia-noite em UTC
// e, no fuso do Brasil, apareceria como o dia anterior
// texto em outro formato volta como veio
export function formatarData(texto: string): string {
  const partes = /^(\d{4})-(\d{2})-(\d{2})$/.exec(texto)
  if (partes === null) return texto
  const [, ano, mes, dia] = partes
  return `${dia}/${mes}/${ano}`
}
