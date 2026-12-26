function withOpacityValue(variable) {
  return ({ opacityValue }) => {
    if (opacityValue === undefined) {
      return `rgb(var(${variable}))`;
    }
    return `rgb(var(${variable}) / ${opacityValue})`;
  };
}

module.exports = {
  darkMode: 'class',
  important: true,
  content: ['./src/**/*.{html,js,jsx,ts,tsx}'],
  // 禁用全局 preflight 防止影响存量 Antd v4 页面；shadcn 组件通过 .davis-ui 局部基线隔离
  corePlugins: {
    preflight: false,
  },
  variants: {
    extend: {
      borderWidth: ['last'],
    },
  },
  plugins: [
    function ({ addVariant }) {
      addVariant('children', '& > *');
      addVariant('children-icon', '& > svg');
      addVariant('children-icon2', '& > .anticon > svg');
    },
    require('tailwindcss-animate'),
  ],
  theme: {
    extend: {
      spacing: {
        4.5: '1.125rem',
        3.5: '0.875rem',
      },
      borderRadius: {
        lg: 'var(--radius)',
        md: 'calc(var(--radius) - 2px)',
        sm: 'calc(var(--radius) - 4px)',
      },
      colors: {
        fc: {
          50: withOpacityValue('--fc-fill-1'),
          100: withOpacityValue('--fc-fill-2'),
          200: withOpacityValue('--fc-fill-3'),
          300: withOpacityValue('--fc-fill-4'),
          400: withOpacityValue('--fc-fill-5'),
          500: withOpacityValue('--fc-fill-6'),
          600: withOpacityValue('--fc-fill-7'),
        },
        background: withOpacityValue('--davis-background'),
        foreground: withOpacityValue('--davis-foreground'),
        card: {
          DEFAULT: withOpacityValue('--davis-card'),
          foreground: withOpacityValue('--davis-card-foreground'),
        },
        popover: {
          DEFAULT: withOpacityValue('--davis-popover'),
          foreground: withOpacityValue('--davis-popover-foreground'),
        },
        primary: {
          DEFAULT: withOpacityValue('--fc-fill-primary'),
          foreground: withOpacityValue('--davis-primary-foreground'),
        },
        secondary: {
          DEFAULT: withOpacityValue('--davis-secondary'),
          foreground: withOpacityValue('--davis-secondary-foreground'),
        },
        muted: {
          DEFAULT: withOpacityValue('--davis-muted'),
          foreground: withOpacityValue('--davis-muted-foreground'),
        },
        accent: {
          DEFAULT: withOpacityValue('--davis-accent'),
          foreground: withOpacityValue('--davis-accent-foreground'),
        },
        destructive: {
          DEFAULT: withOpacityValue('--davis-destructive'),
          foreground: withOpacityValue('--davis-destructive-foreground'),
        },
        border: withOpacityValue('--davis-border'),
        input: withOpacityValue('--davis-input'),
        ring: withOpacityValue('--davis-ring'),
        success: withOpacityValue('--fc-fill-success'),
        warning: withOpacityValue('--fc-fill-warning'),
        alert: withOpacityValue('--fc-fill-alert'),
        error: withOpacityValue('--fc-fill-error'),
        'primary-pale': '#F0ECF9',
        'primary-light': '#DAC7FF',
        ant: '#D9D9D9',
      },
      backgroundImage: {
        'gradient-offer': 'linear-gradient(28deg, #7438d0 0%, #6437d0 36%, #6437ce 57%, #5148ce 100%)',
      },
      boxShadow: {
        mf: 'rgba(0, 0, 0, 0.09) 0px 3px 12px',
      },
      transitionProperty: {
        width: 'width',
        height: 'height',
        spacing: 'margin, padding',
      },
      fontFamily: {
        default: ['Inter UI', 'PingFangSC-Regular', 'microsoft yahei ui', 'microsoft yahei', 'simsun', 'sans-serif'],
        'bold-family': ['PingFangSC-Medium', 'Microsoft YaHei Bold'],
      },
    },
    textColor: (theme) => ({
      ...theme('colors'),
      title: 'var(--fc-text-1)',
      main: 'var(--fc-text-2)',
      hint: 'var(--fc-text-3)',
      soft: 'var(--fc-text-4)',
      disable: 'var(--fc-text-5)',
      link: 'var(--fc-text-link)',
      placeholder: 'var(--fc-text-placeholder)',
    }),
    screens: {
      xs: '320px',
      sm: '640px',
      md: '768px',
      lg: '1024px',
      xl: '1280px',
      xl2: '1440px',
      '2xl': '1536px',
      '3xl': '1680px',
      '4xl': '1920px',
    },
    fontSize: {
      xs: ['11px', '16px'],
      sm: ['12px', '18px'],
      base: ['12px', '22px'],
      md: ['14px', '22px'],
      lg: ['16px', '24px'],
      xl: ['18px', '28px'],
      l1: ['14px', '22px'],
      l2: ['16px', '24px'],
      l3: ['18px', '28px'],
      l4: ['24px', '36px'],
      l5: ['28px', '42px'],
      l6: ['32px', '48px'],
      l7: ['36px', '54px'],
    },
  },
};
