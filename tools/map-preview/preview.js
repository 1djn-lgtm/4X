#!/usr/bin/env node
/**
 * Browser-free hex map preview generator.
 * Input: JSON array of {q, r, terrain}; output: SVG.
 *
 * Example:
 *   node tools/map-preview/preview.js tools/map-preview/sample-map.json /tmp/empire-map.svg
 */
const fs = require("node:fs");
const path = require("node:path");

const COLORS = {
  plains: "#78975b",
  forest: "#315f43",
  hills: "#9d8657",
  mountain: "#8b969b",
  water: "#397da0",
  desert: "#c5a36d",
};

function hexPoint(q, r, size, offsetX, offsetY) {
  return [
    offsetX + size * 1.5 * q,
    offsetY + size * Math.sqrt(3) * (r + q / 2),
  ];
}

function hexVertices(cx, cy, size) {
  return Array.from({ length: 6 }, (_, index) => {
    const angle = Math.PI * index / 3;
    return [
      (cx + size * Math.cos(angle)).toFixed(2),
      (cy + size * Math.sin(angle)).toFixed(2),
    ].join(",");
  }).join(" ");
}

function renderMap(tiles, size = 25) {
  if (!Array.isArray(tiles) || tiles.length === 0) throw new Error("Map must contain at least one tile");
  for (const tile of tiles) {
    if (!Number.isInteger(tile.q) || !Number.isInteger(tile.r) || !COLORS[tile.terrain]) {
      throw new Error("Invalid tile: " + JSON.stringify(tile));
    }
  }
  const extent = tiles.map(tile => hexPoint(tile.q, tile.r, size, 0, 0));
  const pad = size + 8;
  const minX = Math.min(...extent.map(p => p[0])) - pad;
  const maxX = Math.max(...extent.map(p => p[0])) + pad;
  const minY = Math.min(...extent.map(p => p[1])) - pad;
  const maxY = Math.max(...extent.map(p => p[1])) + pad;
  const width = maxX - minX;
  const height = maxY - minY;
  const polygons = tiles.map(tile => {
    const point = hexPoint(tile.q, tile.r, size, -minX, -minY);
    const points = hexVertices(point[0], point[1], size - 1);
    const title = tile.terrain + " (" + tile.q + ", " + tile.r + ")";
    return '<polygon points="' + points + '" fill="' + COLORS[tile.terrain] +
      '" stroke="#1b3035" stroke-width="1.5"><title>' + title + '</title></polygon>';
  }).join("\n");
  return '<?xml version="1.0" encoding="UTF-8"?>\n' +
    '<svg xmlns="http://www.w3.org/2000/svg" width="' + width + '" height="' + height +
    '" viewBox="0 0 ' + width + ' ' + height + '">' +
    '<rect width="100%" height="100%" fill="#13232b"/>' + polygons + '</svg>\n';
}

function main() {
  const input = process.argv[2] || path.join(__dirname, "sample-map.json");
  const output = process.argv[3] || path.join(process.cwd(), "empire-map.svg");
  const tiles = JSON.parse(fs.readFileSync(input, "utf8"));
  fs.writeFileSync(output, renderMap(tiles), "utf8");
  process.stdout.write("Wrote " + tiles.length + " hexes to " + output + "\n");
}

if (require.main === module) main();
module.exports = { renderMap, hexPoint };
