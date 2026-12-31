export interface DemoAccount {
  email: string;
  password: string;
}

function requiredEnv(name: string): string {
  const value = process.env[name];
  if (!value || !value.trim()) {
    throw new Error(
      `Missing required environment variable ${name} for Playwright E2E. Run with: bun --env-file ../.env.example run test:e2e`
    );
  }
  return value;
}

export function getDemoAccount(role: 'citizen' | 'operator' | 'crew' | 'admin'): DemoAccount {
  switch (role) {
    case 'citizen':
      return {
        email: requiredEnv('E2E_CITIZEN_EMAIL'),
        password: requiredEnv('DEMO_CITIZEN_PASSWORD')
      };
    case 'operator':
      return {
        email: requiredEnv('E2E_OPERATOR_EMAIL'),
        password: requiredEnv('DEMO_OPERATOR_PASSWORD')
      };
    case 'crew':
      return {
        email: requiredEnv('E2E_CREW_EMAIL'),
        password: requiredEnv('DEMO_CREW_PASSWORD')
      };
    case 'admin':
      return {
        email: requiredEnv('E2E_ADMIN_EMAIL'),
        password: requiredEnv('DEMO_ADMIN_PASSWORD')
      };
  }
}
