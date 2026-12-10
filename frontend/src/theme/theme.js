import { createTheme } from '@mantine/core'

// Ten shades ending in Dried Plum (#6e1e3b) at index 9.
const bb = [
  '#fbeef2', '#f3d9e1', '#e6b4c3', '#d78ca3', '#ca6a86',
  '#b95372', '#a64060', '#8f3050', '#7d2644', '#6e1e3b',
]

const EASE = 'cubic-bezier(0.23, 1, 0.32, 1)'

export const theme = createTheme({
  black: '#6e1e3b',
  // Mantine turns its own transitions (modals, menus, drawers) off under prefers-reduced-motion.
  respectReducedMotion: true,
  autoContrast: true,
  primaryColor: 'bb',
  primaryShade: 9,
  colors: { bb },
  // Font stacks live in index.css so they are defined once.
  fontFamily: 'var(--font-body)',
  headings: {
    fontFamily: 'var(--font-display)',
    fontWeight: '400',
  },
  defaultRadius: 'md',
  components: {
    Button: { defaultProps: { radius: 'xl' } },
    ActionIcon: { defaultProps: { radius: 'xl' } },
    Modal: { defaultProps: { transitionProps: { transition: 'pop', duration: 200, timingFunction: EASE } } },
    Drawer: { defaultProps: { transitionProps: { duration: 280, timingFunction: 'cubic-bezier(0.32, 0.72, 0, 1)' } } },
    Menu: { defaultProps: { transitionProps: { transition: 'pop', duration: 150, timingFunction: EASE } } },
    Popover: { defaultProps: { transitionProps: { transition: 'pop', duration: 150, timingFunction: EASE } } },
    Badge: { defaultProps: { radius: 'xl' } },
    TextInput: { defaultProps: { radius: 'md' } },
    PasswordInput: { defaultProps: { radius: 'md' } },
    NumberInput: { defaultProps: { radius: 'md' } },
    Select: { defaultProps: { radius: 'md', comboboxProps: { transitionProps: { transition: 'pop', duration: 150, timingFunction: EASE } } } },
    Textarea: { defaultProps: { radius: 'md' } },
  },
})
