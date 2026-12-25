import fs from 'fs-extra';
import path from 'path';
import { fileURLToPath } from 'url';

const __filename = fileURLToPath(import.meta.url);

const TYPES_DIR = path.resolve(process.cwd(), './src/services/types');

async function cleanAndGenerateTypes() {
  try {
    // 1. Clean types directory
    console.log('🧹 Cleaning types directory... TYPES_DIR', TYPES_DIR);
    if (await fs.pathExists(TYPES_DIR)) {
      await fs.remove(TYPES_DIR);
      console.log('✅ Types directory cleaned');
    } else {
      console.log('ℹ️  Types directory does not exist, skipping clean');
    }

    // 2. Ensure directory exists
    await fs.ensureDir(TYPES_DIR);
    console.log('✅ Types cleaned successfully');
  } catch (error) {
    console.error('❌ Error:', error.message);
    process.exit(1);
  }
}

cleanAndGenerateTypes();
