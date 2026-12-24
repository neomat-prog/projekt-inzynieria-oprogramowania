import '@testing-library/jest-dom/vitest';
import { configure } from '@testing-library/react';

// The Docker image runs the tests while compose builds ten Java images on the same cores
// (Codespaces: 4), so findBy* and waitFor get 5 s instead of 1 s.
configure({ asyncUtilTimeout: 5000 });
