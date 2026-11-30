import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router'
import { atualizarSaldo } from '../../hooks/useSaldo'
import { ErroApi } from '../../services/api'
import { realizarMissao } from '../../services/realizacaoService'
import type { MissaoSaidaDTO } from '../../types/missao'
import type { RealizacaoSaidaDTO } from '../../types/realizacao'
import CampoTextarea from '../CampoTextarea'
import MensagemRetorno from '../MensagemRetorno'

interface ConcluirMissaoProps {
  missao: MissaoSaidaDTO
}

interface ValoresConcluir {
  comprovante: string
}

// mesmos limites do RealizacaoBO (backend)
const COMPROVANTE_MINIMO = 10
const COMPROVANTE_MAXIMO = 300
const MENSAGEM_TAMANHO = `O comprovante deve ter entre ${COMPROVANTE_MINIMO} e ${COMPROVANTE_MAXIMO} caracteres.`

const removerEspacos = (valor: string) => valor.trim()

// botão "Concluir missão" do detalhe (só para usuário logado)
// missão manual pede o comprovante; o resultado aparece no lugar do formulário
// os pontos NÃO são enviados: o backend usa os pontos da missão
function ConcluirMissao({ missao }: ConcluirMissaoProps) {
  const manual = missao.validacao === 'MANUAL'
  const [resultado, setResultado] = useState<RealizacaoSaidaDTO | null>(null)
  const [erroApi, setErroApi] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<ValoresConcluir>({ defaultValues: { comprovante: '' } })

  async function enviar(valores: ValoresConcluir) {
    setErroApi(null)
    try {
      const realizacao = await realizarMissao(missao.id, manual ? { comprovante: valores.comprovante } : {})
      setResultado(realizacao)
      // o cabeçalho mostra o saldo novo (na manual não muda, mas a busca é barata)
      void atualizarSaldo()
    } catch (e) {
      setErroApi(e instanceof ErroApi ? e.message : 'Não foi possível concluir a missão. Tente novamente.')
    }
  }

  // depois de concluir: mostra o resultado e um atalho para "Minhas missões"
  if (resultado) {
    const aprovada = resultado.status === 'APROVADA'
    return (
      <div className="flex w-full max-w-[60rem] flex-col items-center gap-[1.2rem]">
        <MensagemRetorno
          tipo="sucesso"
          texto={
            aprovada
              ? `+${resultado.pontos} pontos! Missão concluída.`
              : `Enviada para análise. Você recebe ${resultado.pontos} pontos se a equipe aprovar.`
          }
        />
        <Link to="/conta/missoes" className="font-texto text-[1.5rem] font-semibold text-hover underline">
          Ver minhas missões
        </Link>
      </div>
    )
  }

  return (
    <div className="flex w-full max-w-[60rem] flex-col gap-[1.6rem]">
      {erroApi && <MensagemRetorno tipo="erro" texto={erroApi} />}

      <form noValidate onSubmit={handleSubmit(enviar)} className="flex flex-col gap-[1.6rem] text-left">
        {manual && (
          <CampoTextarea
            id="realizacao-comprovante"
            label="Como você realizou a missão?"
            placeholder="Ex.: Fui de bicicleta ao trabalho de segunda a sexta, cerca de 6 km por dia."
            rows={4}
            register={register('comprovante', {
              setValueAs: removerEspacos,
              required: 'Descreva como você realizou a missão.',
              minLength: { value: COMPROVANTE_MINIMO, message: MENSAGEM_TAMANHO },
              maxLength: { value: COMPROVANTE_MAXIMO, message: MENSAGEM_TAMANHO },
            })}
            erro={errors.comprovante?.message}
          />
        )}

        <button
          type="submit"
          disabled={isSubmitting}
          className="mx-auto inline-block rounded-lg bg-button-pink px-[3.6rem] py-[1.4rem] text-center text-[1.6rem] font-semibold text-white shadow-botao transition-[transform,box-shadow] duration-300 hover:scale-[1.06] hover:shadow-botao-hover disabled:cursor-not-allowed disabled:opacity-70"
        >
          {isSubmitting ? 'Enviando...' : manual ? 'Enviar para análise' : 'Concluir missão'}
        </button>
      </form>
    </div>
  )
}

export default ConcluirMissao
