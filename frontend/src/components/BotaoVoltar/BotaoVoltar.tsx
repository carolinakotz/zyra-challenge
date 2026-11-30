import { useNavigate } from 'react-router'

interface BotaoVoltarProps {
  className?: string
}

// "← Voltar": volta para a página anterior do histórico, como no projeto original
// (usado no detalhe e na edição da missão)
function BotaoVoltar({ className = '' }: BotaoVoltarProps) {
  const navigate = useNavigate()

  return (
    <button
      type="button"
      onClick={() => navigate(-1)}
      className={`font-texto text-[1.4rem] font-semibold text-nav underline-offset-4 transition-colors duration-200 hover:text-hover hover:underline ${className}`}
    >
      ← Voltar
    </button>
  )
}

export default BotaoVoltar
