const FORMATO_REAIS = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

// 552 -> "R$ 5,52"; 123456 -> "R$ 1.234,56"
// os valores chegam da API em centavos inteiros; a divisão por 100 aqui é SÓ para exibir
// (nenhuma conta de dinheiro é feita no frontend)
export function formatarCentavos(centavos: number): string {
  return FORMATO_REAIS.format(centavos / 100)
}
