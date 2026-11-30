import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { ErroApi } from '../../services/api'
import { atualizarNomeConta } from '../../services/contaService'
import type { ContaEntradaDTO, ContaSaidaDTO } from '../../types/conta'
import { formatarData } from '../../utils/formatarData'
import BlocoPerfil from '../BlocoPerfil'
import CampoTexto from '../CampoTexto'
import MensagemRetorno from '../MensagemRetorno'

interface FormularioDadosContaProps {
  conta: ContaSaidaDTO
}

// tira espaços das pontas do nome
const removerEspacos = (valor: string) => valor.trim()

// bloco "Meus dados": nome editável; e-mail e data de cadastro só para leitura
function FormularioDadosConta({ conta }: FormularioDadosContaProps) {
  const [retorno, setRetorno] = useState<{ tipo: 'sucesso' | 'erro'; texto: string } | null>(null)

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<ContaEntradaDTO>({ defaultValues: { nome: conta.nome } })

  async function enviar(valores: ContaEntradaDTO) {
    setRetorno(null)
    try {
      await atualizarNomeConta(valores)
      setRetorno({ tipo: 'sucesso', texto: 'Nome atualizado com sucesso!' })
    } catch (e) {
      setRetorno({
        tipo: 'erro',
        texto: e instanceof ErroApi ? e.message : 'Não foi possível atualizar o nome. Tente novamente.',
      })
    }
  }

  return (
    <BlocoPerfil titulo="Meus dados">
      {retorno && <MensagemRetorno tipo={retorno.tipo} texto={retorno.texto} />}

      {/* e-mail é o login e não muda por aqui */}
      <dl className="grid gap-[1.2rem] font-texto text-[1.5rem] text-text-dark tablet:grid-cols-2">
        <div>
          <dt className="font-medium text-title">E-mail</dt>
          <dd className="break-all">{conta.email}</dd>
        </div>
        <div>
          <dt className="font-medium text-title">Cadastro em</dt>
          <dd>{formatarData(conta.dataCadastro)}</dd>
        </div>
      </dl>

      <form noValidate onSubmit={handleSubmit(enviar)} className="flex flex-col gap-[2rem]">
        {/* limites iguais aos do ContaEntradaDTO (backend) */}
        <CampoTexto
          id="conta-nome"
          label="Nome"
          autoComplete="name"
          register={register('nome', {
            setValueAs: removerEspacos,
            required: 'Informe o nome.',
            minLength: { value: 2, message: 'O nome deve ter entre 2 e 80 caracteres.' },
            maxLength: { value: 80, message: 'O nome deve ter entre 2 e 80 caracteres.' },
          })}
          erro={errors.nome?.message}
        />

        <button type="submit" disabled={isSubmitting} className="block w-full rounded-controle bg-card-green px-[2.4rem] py-[1.3rem] text-center font-texto text-[1.5rem] font-semibold text-title shadow-botao-verde transition-[background-color,transform,box-shadow] duration-300 hover:scale-[1.02] hover:bg-card-dark-green hover:text-text-light-yellow hover:shadow-botao-verde-hover active:scale-[0.99] disabled:cursor-not-allowed disabled:opacity-70 mobile-lg:text-[1.6rem]">
          {isSubmitting ? 'Salvando...' : 'Salvar nome'}
        </button>
      </form>
    </BlocoPerfil>
  )
}

export default FormularioDadosConta
