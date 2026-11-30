import { useCallback, useEffect, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { useFetch } from '../../hooks/useFetch'
import { atualizarSaldo } from '../../hooks/useSaldo'
import { ErroApi } from '../../services/api'
import { resgatarPontos, simularResgate } from '../../services/resgateService'
import type { ResgateSaidaDTO, ResgateSimulacaoSaidaDTO } from '../../types/resgate'
import { formatarCentavos } from '../../utils/formatarCentavos'
import {
  PONTOS_BLOCO_RESGATE,
  PONTOS_MAXIMO_RESGATE,
  PONTOS_MINIMO_RESGATE,
} from '../../utils/rotulosResgate'
import CampoTexto from '../CampoTexto'
import MensagemRetorno from '../MensagemRetorno'

interface FormularioResgateProps {
  // avisa a página para recarregar o saldo e o histórico depois de um resgate
  aoResgatar: () => void
}

interface ValoresResgate {
  pontos: number
}

// o que aparece no lugar do botão: o formulário, a confirmação ou o resultado
type Etapa =
  | { tipo: 'formulario' }
  | { tipo: 'confirmando'; simulacao: ResgateSimulacaoSaidaDTO }
  | { tipo: 'concluido'; resgate: ResgateSaidaDTO }

// espera a pessoa parar de digitar antes de pedir a simulação à API
const ESPERA_SIMULACAO_MS = 400

// mesmas mensagens do ResgateBO (backend)
const MENSAGEM_FORA_DAS_REGRAS = 'O resgate deve ser de no mínimo 600 pontos, em múltiplos de 50.'
const MENSAGEM_ACIMA_DO_MAXIMO = 'O resgate deve ser de no máximo 1.000.000 pontos.'

const CLASSE_BOTAO_PRINCIPAL =
  'inline-block rounded-lg bg-button-pink px-[3.6rem] py-[1.4rem] text-center text-[1.6rem] font-semibold text-white shadow-botao transition-[transform,box-shadow] duration-300 hover:scale-[1.06] hover:shadow-botao-hover disabled:cursor-not-allowed disabled:opacity-70 disabled:hover:scale-100'

const CLASSE_BOTAO_SECUNDARIO =
  'rounded-controle border-[1.5px] border-nav px-[2.4rem] py-[1.2rem] font-texto text-[1.5rem] font-semibold text-nav transition-[background-color,color] duration-200 hover:bg-nav hover:text-white disabled:cursor-not-allowed disabled:opacity-50'

// regra de exibição; quem decide de verdade é o backend
function ehQuantidadeValida(pontos: number): boolean {
  return (
    Number.isInteger(pontos) &&
    pontos >= PONTOS_MINIMO_RESGATE &&
    pontos % PONTOS_BLOCO_RESGATE === 0 &&
    pontos <= PONTOS_MAXIMO_RESGATE
  )
}

// valor, taxa, total e saldo de uma simulação (usado antes e na confirmação)
function ResumoSimulacao({ simulacao }: { simulacao: ResgateSimulacaoSaidaDTO }) {
  const linhas = [
    { rotulo: 'Valor em saldo de transporte', valor: formatarCentavos(simulacao.valorCentavos), destaque: true },
    { rotulo: 'Pontos convertidos', valor: `${simulacao.pontosConvertidos} pts` },
    { rotulo: 'Taxa (15%)', valor: `${simulacao.pontosTaxa} pts` },
    { rotulo: 'Total debitado do saldo', valor: `${simulacao.pontosTotal} pts`, destaque: true },
    { rotulo: 'Seu saldo agora', valor: `${simulacao.saldo} pts` },
  ]
  return (
    <dl className="flex flex-col">
      {linhas.map((linha) => (
        <div
          key={linha.rotulo}
          className="flex items-center justify-between gap-[1.6rem] border-b border-separator-light py-[1rem] last:border-b-0"
        >
          <dt className="font-texto text-[1.5rem] text-text-dark">{linha.rotulo}</dt>
          <dd className={`font-texto text-[1.6rem] text-title ${linha.destaque ? 'font-bold' : 'font-semibold'}`}>
            {linha.valor}
          </dd>
        </div>
      ))}
    </dl>
  )
}

// novo resgate: campo de pontos (de 50 em 50), simulação calculada pela API, confirmação e código no final
// o único número enviado é a quantidade de pontos: valor, taxa e total vêm sempre do backend
function FormularioResgate({ aoResgatar }: FormularioResgateProps) {
  const [etapa, setEtapa] = useState<Etapa>({ tipo: 'formulario' })
  const [erroApi, setErroApi] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)
  // quantidade que vai para a simulação (só depois da espera, e só se for válida)
  const [pontosSimulados, setPontosSimulados] = useState<number | null>(PONTOS_MINIMO_RESGATE)

  const {
    register,
    handleSubmit,
    control,
    formState: { errors },
  } = useForm<ValoresResgate>({ mode: 'onChange', defaultValues: { pontos: PONTOS_MINIMO_RESGATE } })

  // useWatch (e não watch): funciona com o React Compiler e só re-renderiza quando o campo muda
  const pontos = useWatch({ control, name: 'pontos' })
  const valido = ehQuantidadeValida(pontos)

  // a cada mudança no campo, espera um pouco antes de simular (evita uma chamada por tecla)
  useEffect(() => {
    const espera = setTimeout(() => setPontosSimulados(valido ? pontos : null), ESPERA_SIMULACAO_MS)
    return () => clearTimeout(espera)
  }, [pontos, valido])

  // useCallback: nova busca só quando a quantidade simulada muda (sem isso o useFetch entraria em loop)
  const busca = useCallback(
    (sinal: AbortSignal) =>
      pontosSimulados === null ? Promise.resolve(null) : simularResgate(pontosSimulados, sinal),
    [pontosSimulados],
  )
  const { dados: simulacao, carregando, erro: erroSimulacao, recarregar } = useFetch(busca)

  // a simulação na tela precisa ser do valor que está no campo agora (não de um valor antigo)
  const simulacaoAtual = valido && simulacao !== null && simulacao.pontosConvertidos === pontos ? simulacao : null
  const podeResgatar = simulacaoAtual !== null && simulacaoAtual.saldoSuficiente && !carregando

  function pedirConfirmacao() {
    if (!podeResgatar || simulacaoAtual === null) return
    setErroApi(null)
    setEtapa({ tipo: 'confirmando', simulacao: simulacaoAtual })
  }

  async function confirmar(pontosConvertidos: number) {
    setEnviando(true)
    setErroApi(null)
    try {
      // só os pontos: se o corpo tivesse outros campos (valor, taxa...), o backend os ignoraria
      const resgate = await resgatarPontos({ pontosConvertidos })
      setEtapa({ tipo: 'concluido', resgate })
      void atualizarSaldo()
      aoResgatar()
    } catch (e) {
      setErroApi(e instanceof ErroApi ? e.message : 'Não foi possível concluir o resgate. Tente novamente.')
      setEtapa({ tipo: 'formulario' })
      // o saldo pode ter mudado (ex.: outro resgate em outra aba): simula de novo
      recarregar()
    } finally {
      setEnviando(false)
    }
  }

  function novoResgate() {
    setEtapa({ tipo: 'formulario' })
    recarregar()
  }

  // depois do resgate: código de recarga e o aviso de que a integração é simulada
  if (etapa.tipo === 'concluido') {
    const { resgate } = etapa
    return (
      <div className="mx-auto flex max-w-[60rem] flex-col items-center gap-[1.6rem] text-center">
        <MensagemRetorno
          tipo="sucesso"
          texto={`Resgate concluído! ${formatarCentavos(resgate.valorCentavos)} em saldo de transporte.`}
        />
        <p className="font-texto text-[1.5rem] text-text-dark">Seu código de recarga:</p>
        <p className="rounded-xl bg-card-dark-green px-[2.8rem] py-[1.6rem] font-titulo text-[2.6rem] font-black tracking-[0.15em] break-all text-text-light-yellow shadow-cartao">
          {resgate.codigoRecarga}
        </p>
        <p className="font-texto text-[1.4rem] leading-[1.6] text-text-dark">
          {resgate.pontosTotal} pts foram debitados do seu saldo ({resgate.pontosConvertidos} pts convertidos +{' '}
          {resgate.pontosTaxa} pts de taxa).
        </p>
        <p className="rounded-controle border-[1.5px] border-separator-light bg-card-light-yellow p-[1.2rem_2rem] font-texto text-[1.4rem] leading-[1.6] text-text-dark">
          <i className="fa-solid fa-circle-info mr-[0.8rem] text-icon" aria-hidden="true" />
          Integração simulada: a recarga com a RecargaPay é uma demonstração. Nenhum dinheiro real circula e o código
          não vale em nenhum sistema de transporte.
        </p>
        <button type="button" onClick={novoResgate} className={CLASSE_BOTAO_SECUNDARIO}>
          Fazer outro resgate
        </button>
      </div>
    )
  }

  // confirmação antes de debitar os pontos
  if (etapa.tipo === 'confirmando') {
    const { simulacao: confirmada } = etapa
    return (
      <div className="mx-auto flex max-w-[60rem] flex-col gap-[2rem] rounded-xl bg-card-light-green p-[2.4rem] shadow-cartao tablet:p-[3.2rem]">
        <h2 className="text-center font-texto text-[2rem] font-bold text-title">Confirmar resgate?</h2>
        <ResumoSimulacao simulacao={confirmada} />
        <p className="text-center font-texto text-[1.4rem] leading-[1.6] text-text-dark">
          Depois de confirmado, os pontos saem do seu saldo na hora.
        </p>
        <div className="flex flex-wrap justify-center gap-[1.6rem]">
          <button
            type="button"
            onClick={() => setEtapa({ tipo: 'formulario' })}
            disabled={enviando}
            className={CLASSE_BOTAO_SECUNDARIO}
          >
            Voltar
          </button>
          <button
            type="button"
            onClick={() => void confirmar(confirmada.pontosConvertidos)}
            disabled={enviando}
            className={CLASSE_BOTAO_PRINCIPAL}
          >
            {enviando ? 'Resgatando...' : 'Confirmar resgate'}
          </button>
        </div>
      </div>
    )
  }

  const faltam = simulacaoAtual && !simulacaoAtual.saldoSuficiente ? simulacaoAtual.pontosTotal - simulacaoAtual.saldo : 0

  return (
    <div className="mx-auto flex max-w-[60rem] flex-col gap-[1.6rem]">
      {erroApi && <MensagemRetorno tipo="erro" texto={erroApi} />}

      <form
        noValidate
        onSubmit={handleSubmit(pedirConfirmacao)}
        className="flex flex-col gap-[2rem] rounded-xl bg-card-light-green p-[2.4rem] shadow-cartao tablet:p-[3.2rem]"
      >
        <CampoTexto
          id="resgate-pontos"
          label="Quantos pontos você quer converter?"
          type="number"
          min={PONTOS_MINIMO_RESGATE}
          step={PONTOS_BLOCO_RESGATE}
          register={register('pontos', {
            valueAsNumber: true,
            validate: (valor) => {
              if (Number.isInteger(valor) && valor > PONTOS_MAXIMO_RESGATE) return MENSAGEM_ACIMA_DO_MAXIMO
              return ehQuantidadeValida(valor) || MENSAGEM_FORA_DAS_REGRAS
            },
          })}
          erro={errors.pontos?.message}
        />

        {/* a simulação vem da API: o front não faz conta de dinheiro */}
        <div aria-live="polite" className="min-h-[4rem]">
          {simulacaoAtual ? (
            <ResumoSimulacao simulacao={simulacaoAtual} />
          ) : valido && erroSimulacao && !carregando ? (
            <p className="text-center font-texto text-[1.4rem] text-erro-texto">{erroSimulacao.message}</p>
          ) : valido ? (
            <p className="text-center font-texto text-[1.4rem] text-text-dark">Calculando...</p>
          ) : (
            <p className="text-center font-texto text-[1.4rem] text-text-dark">
              Mínimo de 600 pontos, em múltiplos de 50. Cada 50 pontos valem R$ 0,46, com taxa de 15%.
            </p>
          )}
        </div>

        {faltam > 0 && (
          <p className="text-center font-texto text-[1.4rem] font-semibold text-erro-texto">
            Saldo insuficiente: faltam {faltam} pts para este resgate.
          </p>
        )}

        <button type="submit" disabled={!podeResgatar} className={`mx-auto ${CLASSE_BOTAO_PRINCIPAL}`}>
          Resgatar
        </button>
      </form>
    </div>
  )
}

export default FormularioResgate
