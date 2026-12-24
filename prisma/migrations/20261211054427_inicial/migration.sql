-- CreateEnum
CREATE TYPE "PartKind" AS ENUM ('pads', 'disc', 'filter', 'airfilter', 'plug', 'battery', 'shock', 'lamp', 'belt', 'fluid', 'sensor', 'kit', 'clutch', 'engine', 'transmission', 'body');

-- CreateEnum
CREATE TYPE "PartOrigin" AS ENUM ('original', 'alternativo');

-- CreateEnum
CREATE TYPE "Position" AS ENUM ('delantero', 'posterior');

-- CreateEnum
CREATE TYPE "Badge" AS ENUM ('nuevo', 'destacado', 'masVendido');

-- CreateEnum
CREATE TYPE "Fuel" AS ENUM ('gasolina', 'diesel', 'glp', 'hibrido');

-- CreateEnum
CREATE TYPE "Transmission" AS ENUM ('manual', 'automatica');

-- CreateEnum
CREATE TYPE "CustomerType" AS ENUM ('persona', 'empresa');

-- CreateEnum
CREATE TYPE "OrderStatus" AS ENUM ('pagado', 'por_validar', 'preparando', 'en_camino', 'entregado', 'cancelado');

-- CreateEnum
CREATE TYPE "InvoiceType" AS ENUM ('boleta', 'factura');

-- CreateEnum
CREATE TYPE "DiscountKind" AS ENUM ('porcentaje', 'monto');

-- CreateTable
CREATE TABLE "marcas" (
    "id" TEXT NOT NULL,
    "slug" TEXT NOT NULL,
    "name" TEXT NOT NULL,
    "origin" "PartOrigin" NOT NULL,

    CONSTRAINT "marcas_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "categorias" (
    "id" TEXT NOT NULL,
    "slug" TEXT NOT NULL,
    "name" TEXT NOT NULL,
    "description" TEXT NOT NULL,
    "icon" "PartKind" NOT NULL,
    "parentId" TEXT,

    CONSTRAINT "categorias_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "tipos_de_pieza" (
    "slug" TEXT NOT NULL,
    "name" TEXT NOT NULL,

    CONSTRAINT "tipos_de_pieza_pkey" PRIMARY KEY ("slug")
);

-- CreateTable
CREATE TABLE "productos" (
    "id" TEXT NOT NULL,
    "sku" TEXT NOT NULL,
    "slug" TEXT NOT NULL,
    "name" TEXT NOT NULL,
    "shortName" TEXT,
    "description" TEXT NOT NULL,
    "oem" TEXT,
    "ref" TEXT,
    "kind" "PartKind" NOT NULL,
    "origin" "PartOrigin" NOT NULL,
    "position" "Position",
    "badges" "Badge"[],
    "brandId" TEXT NOT NULL,
    "categoryId" TEXT NOT NULL,
    "partTypeSlug" TEXT,
    "price" DECIMAL(10,2) NOT NULL,
    "compareAtPrice" DECIMAL(10,2),
    "cost" DECIMAL(10,2),
    "priceEstimated" BOOLEAN NOT NULL DEFAULT true,
    "stock" INTEGER NOT NULL,
    "stockMin" INTEGER NOT NULL DEFAULT 0,
    "leadTimeDays" INTEGER,
    "warrantyMonths" INTEGER NOT NULL DEFAULT 0,
    "soldCount" INTEGER NOT NULL DEFAULT 0,
    "ratingAvg" DOUBLE PRECISION,
    "ratingCount" INTEGER,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "productos_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "especificaciones" (
    "id" SERIAL NOT NULL,
    "productId" TEXT NOT NULL,
    "label" TEXT NOT NULL,
    "value" TEXT NOT NULL,
    "orden" INTEGER NOT NULL DEFAULT 0,

    CONSTRAINT "especificaciones_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "compatibilidades" (
    "id" SERIAL NOT NULL,
    "productId" TEXT NOT NULL,
    "make" TEXT NOT NULL,
    "model" TEXT NOT NULL,
    "yearFrom" INTEGER NOT NULL,
    "yearTo" INTEGER NOT NULL,
    "engine" TEXT,

    CONSTRAINT "compatibilidades_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "placas" (
    "plate" TEXT NOT NULL,
    "vin" TEXT NOT NULL,
    "make" TEXT NOT NULL,
    "model" TEXT NOT NULL,
    "year" INTEGER NOT NULL,
    "bodyType" TEXT NOT NULL,
    "color" TEXT NOT NULL,
    "engine" TEXT,
    "fuel" "Fuel",
    "transmission" "Transmission",
    "source" TEXT NOT NULL DEFAULT 'padron',
    "fetchedAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "placas_pkey" PRIMARY KEY ("plate")
);

-- CreateTable
CREATE TABLE "clientes" (
    "id" TEXT NOT NULL,
    "email" TEXT NOT NULL,
    "passwordHash" TEXT NOT NULL,
    "salt" TEXT NOT NULL,
    "nombres" TEXT NOT NULL,
    "apellidos" TEXT NOT NULL,
    "telefono" TEXT,
    "documento" TEXT,
    "customerType" "CustomerType" NOT NULL DEFAULT 'persona',
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "clientes_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "direcciones" (
    "id" TEXT NOT NULL,
    "customerId" TEXT NOT NULL,
    "label" TEXT,
    "line" TEXT NOT NULL,
    "district" TEXT NOT NULL,
    "city" TEXT NOT NULL DEFAULT 'Arequipa',
    "reference" TEXT,
    "isDefault" BOOLEAN NOT NULL DEFAULT false,

    CONSTRAINT "direcciones_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "pedidos" (
    "id" TEXT NOT NULL,
    "number" TEXT NOT NULL,
    "customerId" TEXT,
    "customerName" TEXT NOT NULL,
    "customerDoc" TEXT,
    "invoiceType" "InvoiceType" NOT NULL DEFAULT 'boleta',
    "paymentMethod" TEXT NOT NULL,
    "status" "OrderStatus" NOT NULL DEFAULT 'por_validar',
    "subtotal" DECIMAL(10,2) NOT NULL,
    "discount" DECIMAL(10,2) NOT NULL DEFAULT 0,
    "shipping" DECIMAL(10,2) NOT NULL DEFAULT 0,
    "total" DECIMAL(10,2) NOT NULL,
    "couponCode" TEXT,
    "shippingAddress" TEXT,
    "notes" TEXT,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "pedidos_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "lineas_de_pedido" (
    "id" TEXT NOT NULL,
    "orderId" TEXT NOT NULL,
    "productId" TEXT,
    "sku" TEXT NOT NULL,
    "name" TEXT NOT NULL,
    "qty" INTEGER NOT NULL,
    "unitPrice" DECIMAL(10,2) NOT NULL,

    CONSTRAINT "lineas_de_pedido_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "cambios_de_pedido" (
    "id" SERIAL NOT NULL,
    "orderId" TEXT NOT NULL,
    "from" "OrderStatus" NOT NULL,
    "to" "OrderStatus" NOT NULL,
    "note" TEXT,
    "actor" TEXT NOT NULL DEFAULT 'panel',
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "cambios_de_pedido_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "cupones" (
    "code" TEXT NOT NULL,
    "kind" "DiscountKind" NOT NULL,
    "value" DECIMAL(10,2) NOT NULL,
    "minAmount" DECIMAL(10,2),
    "expiresAt" TIMESTAMP(3),
    "active" BOOLEAN NOT NULL DEFAULT true,
    "usageLimit" INTEGER,
    "usedCount" INTEGER NOT NULL DEFAULT 0,

    CONSTRAINT "cupones_pkey" PRIMARY KEY ("code")
);

-- CreateTable
CREATE TABLE "movimientos_billetera" (
    "id" TEXT NOT NULL,
    "customerId" TEXT NOT NULL,
    "amount" DECIMAL(10,2) NOT NULL,
    "concept" TEXT NOT NULL,
    "orderNumber" TEXT,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "movimientos_billetera_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "movimientos_de_stock" (
    "id" SERIAL NOT NULL,
    "productId" TEXT NOT NULL,
    "delta" INTEGER NOT NULL,
    "reason" TEXT NOT NULL,
    "note" TEXT,
    "actor" TEXT NOT NULL DEFAULT 'panel',
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "movimientos_de_stock_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "cambios_de_precio" (
    "id" SERIAL NOT NULL,
    "productId" TEXT NOT NULL,
    "fromPrice" DECIMAL(10,2),
    "toPrice" DECIMAL(10,2) NOT NULL,
    "actor" TEXT NOT NULL DEFAULT 'panel',
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "cambios_de_precio_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "marcas_slug_key" ON "marcas"("slug");

-- CreateIndex
CREATE UNIQUE INDEX "categorias_slug_key" ON "categorias"("slug");

-- CreateIndex
CREATE INDEX "categorias_parentId_idx" ON "categorias"("parentId");

-- CreateIndex
CREATE UNIQUE INDEX "productos_sku_key" ON "productos"("sku");

-- CreateIndex
CREATE UNIQUE INDEX "productos_slug_key" ON "productos"("slug");

-- CreateIndex
CREATE INDEX "productos_categoryId_idx" ON "productos"("categoryId");

-- CreateIndex
CREATE INDEX "productos_brandId_idx" ON "productos"("brandId");

-- CreateIndex
CREATE INDEX "productos_priceEstimated_idx" ON "productos"("priceEstimated");

-- CreateIndex
CREATE INDEX "especificaciones_productId_idx" ON "especificaciones"("productId");

-- CreateIndex
CREATE INDEX "compatibilidades_productId_idx" ON "compatibilidades"("productId");

-- CreateIndex
CREATE INDEX "compatibilidades_make_model_idx" ON "compatibilidades"("make", "model");

-- CreateIndex
CREATE UNIQUE INDEX "clientes_email_key" ON "clientes"("email");

-- CreateIndex
CREATE INDEX "direcciones_customerId_idx" ON "direcciones"("customerId");

-- CreateIndex
CREATE UNIQUE INDEX "pedidos_number_key" ON "pedidos"("number");

-- CreateIndex
CREATE INDEX "pedidos_status_idx" ON "pedidos"("status");

-- CreateIndex
CREATE INDEX "pedidos_createdAt_idx" ON "pedidos"("createdAt");

-- CreateIndex
CREATE INDEX "lineas_de_pedido_orderId_idx" ON "lineas_de_pedido"("orderId");

-- CreateIndex
CREATE INDEX "cambios_de_pedido_orderId_idx" ON "cambios_de_pedido"("orderId");

-- CreateIndex
CREATE INDEX "movimientos_billetera_customerId_idx" ON "movimientos_billetera"("customerId");

-- CreateIndex
CREATE INDEX "movimientos_de_stock_productId_idx" ON "movimientos_de_stock"("productId");

-- CreateIndex
CREATE INDEX "cambios_de_precio_productId_idx" ON "cambios_de_precio"("productId");

-- AddForeignKey
ALTER TABLE "categorias" ADD CONSTRAINT "categorias_parentId_fkey" FOREIGN KEY ("parentId") REFERENCES "categorias"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "productos" ADD CONSTRAINT "productos_brandId_fkey" FOREIGN KEY ("brandId") REFERENCES "marcas"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "productos" ADD CONSTRAINT "productos_categoryId_fkey" FOREIGN KEY ("categoryId") REFERENCES "categorias"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "productos" ADD CONSTRAINT "productos_partTypeSlug_fkey" FOREIGN KEY ("partTypeSlug") REFERENCES "tipos_de_pieza"("slug") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "especificaciones" ADD CONSTRAINT "especificaciones_productId_fkey" FOREIGN KEY ("productId") REFERENCES "productos"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "compatibilidades" ADD CONSTRAINT "compatibilidades_productId_fkey" FOREIGN KEY ("productId") REFERENCES "productos"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "direcciones" ADD CONSTRAINT "direcciones_customerId_fkey" FOREIGN KEY ("customerId") REFERENCES "clientes"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "pedidos" ADD CONSTRAINT "pedidos_customerId_fkey" FOREIGN KEY ("customerId") REFERENCES "clientes"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "pedidos" ADD CONSTRAINT "pedidos_couponCode_fkey" FOREIGN KEY ("couponCode") REFERENCES "cupones"("code") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "lineas_de_pedido" ADD CONSTRAINT "lineas_de_pedido_orderId_fkey" FOREIGN KEY ("orderId") REFERENCES "pedidos"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "lineas_de_pedido" ADD CONSTRAINT "lineas_de_pedido_productId_fkey" FOREIGN KEY ("productId") REFERENCES "productos"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "cambios_de_pedido" ADD CONSTRAINT "cambios_de_pedido_orderId_fkey" FOREIGN KEY ("orderId") REFERENCES "pedidos"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "movimientos_billetera" ADD CONSTRAINT "movimientos_billetera_customerId_fkey" FOREIGN KEY ("customerId") REFERENCES "clientes"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "movimientos_de_stock" ADD CONSTRAINT "movimientos_de_stock_productId_fkey" FOREIGN KEY ("productId") REFERENCES "productos"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "cambios_de_precio" ADD CONSTRAINT "cambios_de_precio_productId_fkey" FOREIGN KEY ("productId") REFERENCES "productos"("id") ON DELETE CASCADE ON UPDATE CASCADE;
