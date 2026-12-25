const axios = require('axios');
const fs = require('fs');
const path = require('path');

// Import shared YApi configuration
const yapiConfig = require('./yapi-config.js');

// YApi base URL
const YAPI_BASE_URL = yapiConfig.serverUrl.replace(/\/$/, '');

/**
 * Fetch interface list for a specific category
 * @param {Object} category - Category configuration
 * @param {string} category.category_name - Category name
 * @param {number} category.category_id - Category ID
 * @param {string} category.token - Project token
 * @returns {Promise<Array>} Interface list
 */
async function fetchCategoryInterfaces(category) {
  try {
    const response = await axios.get(`${YAPI_BASE_URL}/api/interface/list_cat`, {
      params: {
        catid: category.category_id,
        token: category.token,
        page: 1,
        limit: 1000, // Get all interfaces
      },
    });

    if (response.data.errcode !== 0) {
      console.error(`Error fetching category ${category.category_name}:`, response.data.errmsg);
      return [];
    }

    const interfaces = response.data.data.list || [];
    console.log(
      `✓ Fetched ${interfaces.length} interfaces from category: ${category.category_name}`,
    );

    // Filter and return only required fields
    return interfaces.map((item) => ({
      title: item.title,
      path: item.path,
      method: item.method,
    }));
  } catch (error) {
    console.error(`Error fetching category ${category.category_name}:`, error.message);
    return [];
  }
}

/**
 * Generate markdown document from interface data
 * @param {Array} categoriesData - Array of category data with interfaces
 * @returns {string} Markdown content
 */
function generateMarkdown(categoriesData) {
  let markdown = '# 接口列表\n\n';

  categoriesData.forEach(({ category, interfaces }) => {
    markdown += `## ${category.category_name}\n\n`;

    if (interfaces.length === 0) {
      markdown += '_暂无接口_\n\n';
    } else {
      interfaces.forEach((item) => {
        markdown += `- ${item.title} \`${item.path}\` **${item.method}**\n`;
      });
      markdown += '\n';
    }
  });

  return markdown;
}

/**
 * Main function to get API list and generate markdown document
 * @param {Array} categories - Array of category configurations
 * @param {Object} options - Options
 * @param {string} options.outputPath - Output file path (default: './api-list.md')
 * @returns {Promise<void>}
 */
async function getApiList(categories, options = {}) {
  const { outputPath = './src/api/api-list.md' } = options;

  console.log('Starting to fetch API list...\n');

  // Fetch all categories in parallel
  const categoriesData = await Promise.all(
    categories.map(async (category) => {
      const interfaces = await fetchCategoryInterfaces(category);
      return { category, interfaces };
    }),
  );

  // Generate markdown
  const markdown = generateMarkdown(categoriesData);

  // Write to file
  const outputFilePath = path.resolve(process.cwd(), outputPath);
  fs.writeFileSync(outputFilePath, markdown, 'utf-8');

  console.log(`\n✓ API list generated successfully!`);
  console.log(`✓ Output file: ${outputFilePath}`);

  // Print summary
  console.log('\n--- Summary ---');
  categoriesData.forEach(({ category, interfaces }) => {
    console.log(`${category.category_name}: ${interfaces.length} interfaces`);
  });
}

// Export function
module.exports = { getApiList };

// Main execution when run directly
if (require.main === module) {
  // Convert config format to match function parameters
  const categories = yapiConfig.projects.flatMap((project) =>
    project.categories.map((category) => ({
      category_name: category.name,
      category_id: category.id,
      token: project.token,
    })),
  );

  getApiList(categories, { outputPath: yapiConfig.apiDocOutputPath })
    .then(() => console.log('\n✓ Done!'))
    .catch((err) => {
      console.error('\n✗ Error:', err);
      process.exit(1);
    });
}
