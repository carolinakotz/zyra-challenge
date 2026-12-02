import { useEffect, useRef } from 'react'

interface MensagemRetornoProps {
  tipo: 'sucesso' | 'erro'
  texto: string
}

// aviso centralizado no topo da página (ex.: depois de cadastrar, editar ou excluir uma missão)
// quando aparece (ou muda de texto), a página rola até ele: sem isso, quem enviou um formulário
// longo lá embaixo não veria o aviso
//   - aviso no começo da página (o caso comum): volta ao topo, com o título da página visível;
//   - aviso mais abaixo (ex.: no bloco "Excluir minha conta"): rola só até ele
function MensagemRetorno({ tipo, texto }: MensagemRetornoProps) {
  const avisoRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    const aviso = avisoRef.current
    if (!aviso) return
    // quem pediu menos movimento no sistema operacional recebe a rolagem sem animação
    const comportamento = window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth'
    // distância do aviso até o começo da página (não da tela)
    const posicaoNaPagina = aviso.getBoundingClientRect().top + window.scrollY
    if (posicaoNaPagina < window.innerHeight) {
      window.scrollTo({ top: 0, behavior: comportamento })
    } else {
      aviso.scrollIntoView({ behavior: comportamento, block: 'start' })
    }
  }, [tipo, texto])

  const estilos =
    tipo === 'sucesso'
      ? 'border-sucesso-borda bg-sucesso-fundo text-sucesso-texto'
      : 'border-erro-borda bg-erro-fundo text-erro-texto'

  return (
    // scroll-mt: deixa espaço para o cabeçalho fixo (sticky), que senão cobriria o aviso
    <div
      ref={avisoRef}
      role="status"
      aria-live="polite"
      className={`mx-auto mb-[2.4rem] max-w-[76rem] scroll-mt-[12rem] rounded-controle border-[1.5px] p-[1.4rem_2.4rem] text-center font-texto text-[1.5rem] font-medium ${estilos}`}
    >
      {texto}
    </div>
  )
}

export default MensagemRetorno
