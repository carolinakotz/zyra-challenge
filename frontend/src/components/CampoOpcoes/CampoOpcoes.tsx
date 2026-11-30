import type { UseFormRegisterReturn } from 'react-hook-form'

export interface OpcaoCampo {
  valor: string
  rotulo: string
  descricao: string
}

interface CampoOpcoesProps {
  id: string
  legenda: string
  opcoes: OpcaoCampo[]
  // retorno do register('campo', regras) do react-hook-form
  register: UseFormRegisterReturn
  erro?: string
}

// grupo de opções em que só uma pode ser escolhida (botões de rádio), cada uma com um texto explicativo
function CampoOpcoes({ id, legenda, opcoes, register, erro }: CampoOpcoesProps) {
  const idErro = `erro-${id}`

  return (
    <fieldset aria-describedby={erro ? idErro : undefined} className="flex flex-col gap-[0.8rem]">
      <legend className="mb-[0.8rem] font-texto text-[1.5rem] font-medium text-title">{legenda}</legend>

      <div className="flex flex-col gap-[1.2rem]">
        {opcoes.map((opcao) => {
          const idOpcao = `${id}-${opcao.valor.toLowerCase()}`
          return (
            // a opção inteira é clicável; has-checked destaca a escolhida
            <label
              key={opcao.valor}
              htmlFor={idOpcao}
              className="flex cursor-pointer items-start gap-[1.2rem] rounded-controle border-[1.5px] border-separator-light p-[1.4rem_1.6rem] transition-colors duration-200 hover:border-nav has-checked:border-nav has-checked:bg-card-light-green"
            >
              <input
                id={idOpcao}
                type="radio"
                value={opcao.valor}
                className="mt-[0.3rem] h-[1.8rem] w-[1.8rem] shrink-0 accent-nav"
                {...register}
              />
              <span className="flex flex-col gap-[0.4rem]">
                <span className="font-texto text-[1.5rem] font-semibold text-title">{opcao.rotulo}</span>
                <span className="font-texto text-[1.4rem] leading-[1.6] text-text-dark">{opcao.descricao}</span>
              </span>
            </label>
          )
        })}
      </div>

      {/* min-h reserva o espaço da mensagem, igual ao CampoTexto */}
      <small id={idErro} role="alert" className="min-h-[1.6rem] font-texto text-[1.2rem] text-erro">
        {erro}
      </small>
    </fieldset>
  )
}

export default CampoOpcoes
