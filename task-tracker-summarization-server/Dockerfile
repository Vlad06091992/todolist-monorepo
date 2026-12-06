# ---------- builder ----------
FROM node:24.15-alpine as builder
USER node

WORKDIR /home/app
COPY --chown=node package.json package-lock.json ./
RUN npm ci

COPY --chown=node . .
RUN npm run build
RUN npm ci --omit=dev

# ---------- runner ----------
FROM node:24.15-alpine AS runner
USER node
WORKDIR /app

COPY --chown=node --from=builder /home/app/node_modules ./node_modules
COPY --chown=node --from=builder /home/app/dist/ ./dist
COPY --chown=node --from=builder /home/app/package.json ./

CMD node /app/dist/main.js


