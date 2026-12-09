import { Snowflake } from 'lucide-react'
import { useLanguage } from '../i18n.js'
import { useSiteSettings } from '../site-settings.js'

export function WinterGreeting({ children = null }) {
  const { newYear } = useSiteSettings()
  const language = useLanguage()
  if (!newYear) return children
  return <span className="winter-salute"><Snowflake size={16} aria-hidden="true" />
    {language === 'en' ? 'Happy New Year!' : 'С Новым годом!'}
  </span>
}

export function WinterCanopy() {
  const { newYear } = useSiteSettings()
  if (!newYear) return null
  return <div className="winter-canopy" aria-hidden="true">
    <img className="winter-tree" src="/art/winter/snow-tree.webp" width="480" height="720" alt="" />
    <i className="winter-snow" />
  </div>
}
