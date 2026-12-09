const byId = (id) => document.getElementById(id);
const basket = new Map();
const filters = byId('filters');
const signIn = byId('sign-in');
const signInForm = byId('sign-in-form');
const accountButton = byId('account-button');
const checkoutButton = byId('checkout');
const downloadButton = byId('download-invoice');
const omr = new Intl.NumberFormat('en-OM', { minimumFractionDigits: 3, maximumFractionDigits: 3 });
const categories = { CLOTHES: 'Clothes', ELECTRONICS: 'Electronics', FURNITURE: 'Furniture', TOYS: 'Toys' };

let account = null;
let authorization = null;
let receipt = null;
let receiptOwnerId = null;
let placingOrder = false;
let downloadingInvoice = false;
let page = 0;
let catalogRequest;

function element(tag, text, className) {
    const node = document.createElement(tag);
    if (text != null) node.textContent = text;
    if (className) node.className = className;
    return node;
}

function button(label, action, accessibleName) {
    const control = element('button', label);
    control.type = 'button';
    if (accessibleName) control.setAttribute('aria-label', accessibleName);
    control.addEventListener('click', action);
    return control;
}

function message(id, text) {
    const node = byId(id);
    node.textContent = text;
    node.hidden = !text;
}

function money(amount) {
    return omr.format(amount) + ' OMR';
}

async function api(path, { method = 'GET', auth, body, signal } = {}) {
    const headers = new Headers();
    if (auth) headers.set('Authorization', auth);
    if (body) headers.set('Content-Type', 'application/json');
    const response = await fetch(path, {
        method, headers, signal, credentials: 'omit', redirect: 'error',
        body: body ? JSON.stringify(body) : undefined
    });
    if (response.ok) return response;

    const details = await response.json().catch(() => null);
    const error = new Error(details?.message || 'The Bazaar API could not complete the request.');
    error.status = response.status;
    throw error;
}

function updateAccount() {
    accountButton.textContent = account ? 'Sign out' : 'Sign in';
    accountButton.title = account ? 'Signed in as ' + account.fullName : '';
    accountButton.disabled = placingOrder || downloadingInvoice;
}

function clearAccount() {
    authorization = null;
    account = null;
    receipt = null;
    receiptOwnerId = null;
    byId('confirmation').hidden = true;
    updateAccount();
    renderBasket();
}

function openSignIn() {
    message('sign-in-error', '');
    signIn.showModal();
}

accountButton.addEventListener('click', () => {
    if (!account) return openSignIn();
    clearAccount();
    byId('announcement').textContent = 'Signed out. Your basket is still available.';
});

byId('close-sign-in').addEventListener('click', () => signIn.close());

signInForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const submit = signInForm.querySelector('[type="submit"]');
    if (submit.disabled) return;
    submit.disabled = true;
    submit.textContent = 'Signing in…';
    message('sign-in-error', '');
    const { email, password } = signInForm.elements;
    const bytes = new TextEncoder().encode(email.value.trim() + ':' + password.value);
    const auth = 'Basic ' + btoa(Array.from(bytes, (byte) => String.fromCharCode(byte)).join(''));
    password.value = '';
    try {
        const response = await api('/api/me', { auth });
        const user = await response.json();
        if (!signIn.open) return;
        if (user.role !== 'CUSTOMER') {
            message('sign-in-error', 'Use a customer account to place orders.');
            return;
        }
        authorization = auth;
        account = user;
        if (receiptOwnerId !== user.id) {
            receipt = null;
            receiptOwnerId = null;
        }
        byId('confirmation').hidden = !receipt;
        updateAccount();
        renderBasket();
        message('checkout-error', '');
        signIn.close();
        byId('announcement').textContent = 'Signed in as ' + user.fullName + '.';
    } catch (error) {
        message('sign-in-error', error.status === 401
            ? 'Check your email and password, then try again.'
            : 'Sign-in is unavailable. Check your connection and try again.');
    } finally {
        submit.disabled = false;
        submit.textContent = 'Sign in';
    }
});

function changeQuantity(product, quantity, focusKey) {
    if (placingOrder) return;
    if (quantity > 0) basket.set(product.id, { product, quantity });
    else basket.delete(product.id);
    message('checkout-error', '');
    renderBasket(product.id, focusKey);
    byId('announcement').textContent = product.name + (quantity ? ': ' + quantity + ' in basket.' : ' removed.');
}

function renderBasket(focusId, focusKey) {
    let count = 0;
    let subtotal = 0;
    let focusTarget;
    const rows = [];
    for (const { product, quantity } of basket.values()) {
        count += quantity;
        subtotal += Math.round(Number(product.price) * 1000) * quantity;
        const row = element('li', null, 'cart-line');
        row.append(element('strong', product.name, 'line-title'));
        const controls = element('div', null, 'line-controls');
        const decrease = button('−', () => changeQuantity(product, quantity - 1, 'decrease'), 'Decrease ' + product.name + ' quantity');
        const increase = button('+', () => changeQuantity(product, quantity + 1, 'increase'), 'Increase ' + product.name + ' quantity');
        const remove = button('Remove', () => changeQuantity(product, 0, 'remove'), 'Remove ' + product.name);
        remove.className = 'remove';
        decrease.disabled = remove.disabled = placingOrder;
        increase.disabled = placingOrder || quantity >= product.stock;
        controls.append(decrease, element('span', quantity, 'line-quantity'), increase, remove);
        row.append(controls);
        if (quantity > product.stock) row.append(element('p', 'Only ' + product.stock + ' available. Reduce the quantity to continue.', 'error'));
        rows.push(row);
        if (product.id === focusId) {
            focusTarget = focusKey === 'increase' && !increase.disabled ? increase : decrease;
        }
    }
    byId('cart-items').replaceChildren(...rows);
    byId('cart-empty').hidden = count > 0;
    byId('basket-count').textContent = count;
    byId('cart-count').textContent = count + (count === 1 ? ' item' : ' items');
    byId('cart-total').textContent = money(subtotal / 1000);
    checkoutButton.textContent = placingOrder ? 'Placing order…' : account ? 'Place order' : 'Sign in to order';
    checkoutButton.disabled = placingOrder || count === 0;
    if (focusKey) {
        const fallback = byId('cart-items').querySelector('button') || accountButton;
        (focusTarget || fallback).focus();
    }
    for (const add of byId('products').querySelectorAll('button')) {
        const product = add.product;
        add.disabled = placingOrder || (basket.get(product.id)?.quantity ?? 0) >= product.stock;
    }
}

function productRow(product) {
    const row = element('li', null, 'product-row');
    const description = element('div');
    const stock = product.stock > 0 ? product.stock + ' in stock' : 'Out of stock';
    description.append(
        element('p', categories[product.category] + ' · ' + stock, 'product-meta'),
        element('h3', product.name)
    );
    if (product.description) description.append(element('p', product.description, 'product-description'));
    const buy = element('div', null, 'product-buy');
    const add = button('Add to basket', () => {
        changeQuantity(product, (basket.get(product.id)?.quantity ?? 0) + 1);
        if (add.disabled) byId('checkout').focus();
    }, 'Add ' + product.name + ' to basket');
    add.product = product;
    buy.append(element('strong', money(product.price), 'price'), add);
    row.append(description, buy);
    return row;
}

async function loadCatalog(requestedPage = 0) {
    catalogRequest?.abort();
    const request = new AbortController();
    catalogRequest = request;
    const params = new URLSearchParams();
    for (const [name, value] of new FormData(filters)) {
        if (value.trim()) params.set(name, value.trim());
    }
    params.set('page', requestedPage);
    params.set('size', 8);
    byId('catalog-retry').hidden = true;
    byId('catalog-status').textContent = 'Loading products…';
    byId('products').setAttribute('aria-busy', 'true');
    byId('results-count').textContent = '';
    try {
        const response = await api('/api/products?' + params, { signal: request.signal });
        const result = await response.json();
        if (request.signal.aborted) return;
        if (result.totalPages > 0 && requestedPage >= result.totalPages) {
            return loadCatalog(result.totalPages - 1);
        }
        page = result.page;
        for (const product of result.content) {
            const line = basket.get(product.id);
            if (line) line.product = product;
        }
        byId('products').replaceChildren(...result.content.map(productRow));
        byId('results-count').textContent = result.totalElements + (result.totalElements === 1 ? ' product' : ' products');
        byId('catalog-status').textContent = result.content.length ? '' : 'No products found. Try another search or category.';
        byId('pagination').hidden = result.totalPages < 2;
        byId('previous-page').disabled = page <= 0;
        byId('next-page').disabled = page >= result.totalPages - 1;
        byId('page-indicator').textContent = 'Page ' + (page + 1) + ' of ' + result.totalPages;
        renderBasket();
    } catch (error) {
        if (request.signal.aborted) return;
        byId('products').replaceChildren();
        byId('pagination').hidden = true;
        byId('catalog-status').textContent = 'Products could not be loaded. Check your connection and retry.';
        byId('catalog-retry').hidden = false;
    } finally {
        if (!request.signal.aborted) byId('products').setAttribute('aria-busy', 'false');
    }
}

filters.addEventListener('submit', (event) => {
    event.preventDefault();
    loadCatalog();
});
filters.addEventListener('change', (event) => {
    if (event.target.matches('select')) loadCatalog();
});
byId('catalog-retry').addEventListener('click', () => loadCatalog(page));
byId('previous-page').addEventListener('click', () => loadCatalog(page - 1));
byId('next-page').addEventListener('click', () => loadCatalog(page + 1));

checkoutButton.addEventListener('click', async () => {
    if (placingOrder || !basket.size) return;
    if (!account) return openSignIn();
    message('checkout-error', '');
    if ([...basket.values()].some(({ product, quantity }) => quantity > product.stock)) {
        message('checkout-error', 'Reduce the quantities for items with limited stock, then try again.');
        return;
    }
    const items = [...basket].map(([productId, { quantity }]) => ({ productId, quantity }));
    placingOrder = true;
    updateAccount();
    renderBasket();
    try {
        const response = await api('/api/orders', { method: 'POST', auth: authorization, body: { items } });
        const result = await response.json();
        receipt = result.invoice;
        receiptOwnerId = account.id;
        basket.clear();
        byId('order-id').textContent = result.order.id;
        byId('order-total').textContent = money(result.order.total);
        byId('invoice-number').textContent = receipt.invoiceNumber;
        message('invoice-error', '');
        byId('confirmation').hidden = false;
        byId('receipt-title').focus();
        loadCatalog(page);
    } catch (error) {
        if (error.status === 401) {
            clearAccount();
            message('checkout-error', 'Sign in again to place your order. Your basket was kept.');
        } else if (error.status === 409) {
            message('checkout-error', error.message + ' Adjust your basket and try again.');
            loadCatalog(page);
        } else if (error.status === 400 || error.status === 404) {
            message('checkout-error', error.message + ' Check the items and quantities in your basket.');
        } else {
            message('checkout-error', 'Order confirmation is unavailable. Check your orders through the API before trying again.');
        }
    } finally {
        placingOrder = false;
        updateAccount();
        renderBasket();
    }
});

downloadButton.addEventListener('click', async () => {
    if (!receipt || !authorization || downloadingInvoice) return;
    downloadingInvoice = true;
    downloadButton.disabled = true;
    updateAccount();
    message('invoice-error', '');
    const { id, invoiceNumber } = receipt;
    try {
        const response = await api('/api/invoices/' + encodeURIComponent(id) + '/download', { auth: authorization });
        const url = URL.createObjectURL(await response.blob());
        const link = element('a');
        link.href = url;
        link.download = invoiceNumber + '.txt';
        document.body.append(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (error) {
        const text = error.status === 404 ? 'The invoice file is unavailable. Try the download again shortly.'
            : error.status === 401 ? 'The session expired. Sign in again, then retry the download.'
                : 'The invoice could not be downloaded. Please try again.';
        message('invoice-error', text);
        if (error.status === 401) {
            authorization = null;
            account = null;
            byId('confirmation').hidden = true;
            message('checkout-error', text);
            updateAccount();
            renderBasket();
            accountButton.focus();
        }
    } finally {
        downloadingInvoice = false;
        downloadButton.disabled = false;
        updateAccount();
    }
});

loadCatalog();
