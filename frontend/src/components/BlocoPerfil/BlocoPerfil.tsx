import type { ReactNode } from 'react'

interface BlocoPerfilProps {
  titulo: string
  children: ReactNode
}

// caixa com título usada em cada bloco da página "Meu perfil"
function BlocoPerfil({ titulo, children }: BlocoPerfilProps) {
  return (
    <article className="flex flex-col gap-[2rem] rounded-xl bg-card-light-green p-[2.4rem] shadow-cartao tablet:p-[3.2rem]">
      <h2 className="font-texto text-[1.9rem] font-bold text-title">{titulo}</h2>
      {children}
    </article>
  )
}

export default BlocoPerfil
