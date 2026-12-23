import type { Directive } from 'vue'

const REVEAL_CLASS = 'reveal'
const VISIBLE_CLASS = 'is-visible'

/**
 * One observer is shared by every element using the directive
 */
let observer: IntersectionObserver | null = null

function getObserver(): IntersectionObserver | null {
  if (typeof IntersectionObserver === 'undefined') {
    return null
  }

  if (!observer) {
    observer = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (!entry.isIntersecting) {
            continue
          }

          entry.target.classList.add(VISIBLE_CLASS)

          observer?.unobserve(entry.target)
        }
      },
      {
        // Fire slightly before the element reaches the bottom edge
        rootMargin: '0px 0px -10% 0px',
        threshold: 0.1,
      },
    )
  }

  return observer
}

/**
 * Fades and lifts an element into view as it is scrolled to.
 */
export const vReveal: Directive<HTMLElement, number | undefined> = {
  mounted(el, binding) {
    const delay = binding.value ?? 0

    if (delay > 0) {
      el.style.transitionDelay = `${delay}ms`
    }

    const io = getObserver()

    if (!io) {
      return
    }

    el.classList.add(REVEAL_CLASS)
    io.observe(el)
  },

  unmounted(el) {
    observer?.unobserve(el)
  },
}
