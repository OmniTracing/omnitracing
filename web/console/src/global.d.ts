declare module '*.md' {
  const content: any;
  export default content;
}

declare global {
  interface Window {
    '&': any;
    JQuery: {
      daterangepicker: Function;
    };
    reporter?: any;
  }
}

declare module '*.svg' {
  import * as React from 'react';
  const ReactComponent: React.FunctionComponent<React.SVGProps<SVGSVGElement>>;
  export default ReactComponent;
}
