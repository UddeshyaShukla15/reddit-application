/**
 * infinite-scroll.js
 * ─────────────────────────────────────────────────────────────────────────────
 * Provides a single InfiniteScroll class used by posts.html, subreddit-view.html,
 * profile.html, and search-results.html.
 *
 * HOW IT WORKS
 * ─────────────
 * 1. The server renders the FIRST PAGE (10 items) as normal HTML via Thymeleaf.
 * 2. A hidden <div id="scroll-meta"> carries data attributes:
 *       data-has-more="true/false"   whether more pages exist
 *       data-total-count="N"         total result count
 *       data-api-url="/api/…"        the JSON endpoint to hit
 *       data-extra-params="…"        extra &key=val query params
 * 3. IntersectionObserver watches a sentinel element at the bottom of the list.
 *    When the sentinel enters the viewport, the next page is fetched via fetch().
 * 4. The JSON response is rendered into HTML by renderPost() / renderSearchItem()
 *    and appended to the container.
 * 5. When the server says hasMore=false, the observer disconnects and a
 *    "You've reached the end" message is shown.
 *
 * LIMITS
 * ────────
 * • PAGE_SIZE = 10 items per request (set on the server).
 * • MAX_PAGES = 50  → at most 500 items can be loaded per session (configurable below).
 *   After that the sentinel is removed and a "Load limit reached" notice appears.
 *   This prevents runaway fetches on very large datasets.
 * • The sentinel fires only when it is ≥ 80 % visible in the viewport, giving a
 *   comfortable look-ahead trigger.
 */

const MAX_PAGES = 50; // hard cap: 50 pages × 10 items = 500 items max

class InfiniteScroll {
    /**
     * @param {object} opts
     * @param {string}  opts.containerId  – id of the <div> to append new items into
     * @param {string}  opts.sentinelId   – id of the sentinel element to observe
     * @param {string}  opts.apiUrl       – base fetch URL
     * @param {string}  opts.extraParams  – extra query string (e.g. "&feed=home")
     * @param {string}  opts.type         – "posts" | "search-posts" | "search-comments"
     *                                      | "search-communities" | "search-people"
     * @param {boolean} opts.hasMore      – whether there are more pages after page 0
     * @param {number}  opts.sessionUserId– logged-in user's id (for edit/delete menus)
     * @param {string}  opts.searchQuery  – (optional) highlighted search term
     */
    constructor(opts) {
        this.container    = document.getElementById(opts.containerId);
        this.sentinel     = document.getElementById(opts.sentinelId);
        this.apiUrl       = opts.apiUrl;
        this.extraParams  = opts.extraParams || '';
        this.type         = opts.type || 'posts';
        this.hasMore      = opts.hasMore;
        this.sessionUserId= opts.sessionUserId || null;
        this.searchQuery  = opts.searchQuery || '';
        this.currentPage  = 0; // page 0 was already rendered by the server
        this.loading      = false;

        if (!this.hasMore || !this.container || !this.sentinel) return;

        this.observer = new IntersectionObserver(
            entries => { if (entries[0].isIntersecting && !this.loading) this.loadNext(); },
            {
                root: null,
                rootMargin: '200px', // trigger BEFORE reaching bottom
                threshold: 0
            }
        );
        this.observer.observe(this.sentinel);
    }

    async loadNext() {
        if (this.loading) return;

        // Hard cap guard
        if (this.currentPage + 1 >= MAX_PAGES) {
            this.showEndMessage('Load limit reached (500 items). <a href="">Refresh</a> to start over.');
            this.stop();
            return;
        }

        this.loading = true;
        this.showSpinner(true);

        const nextPage = this.currentPage + 1;
        const url = `${this.apiUrl}?page=${nextPage}${this.extraParams}`;

        try {
            const res  = await fetch(url);
            const data = await res.json();

            const items = data.posts || data.items || [];
            items.forEach(item => {
                const el = this.render(item);
                if (el) {
                    this.container.appendChild(el);
                    // Force video elements to load after DOM attachment
                    // (some browsers skip resource fetch when src is set via innerHTML
                    // before the element is connected to the document)
                    el.querySelectorAll('video').forEach(v => v.load());
                }
            });

            this.currentPage = nextPage;
            this.hasMore = data.hasMore;

            if (!this.hasMore) {
                this.showEndMessage("You've reached the end.");
                this.stop();
            }
        } catch (err) {
            console.error('InfiniteScroll fetch error:', err);
        } finally {
            this.loading = false;
            this.showSpinner(false);
        }
    }

    stop() {
        if (this.observer) this.observer.disconnect();
        if (this.sentinel) this.sentinel.remove();
    }

    showSpinner(visible) {
        const el = document.getElementById('scroll-spinner');
        if (el) el.style.display = visible ? 'flex' : 'none';
    }

    showEndMessage(html) {
        const el = document.getElementById('scroll-end');
        if (el) { el.innerHTML = html; el.style.display = 'block'; }
    }

    render(item) {
        switch (this.type) {
            case 'posts':              return this.renderPost(item);
            case 'search-posts':       return this.renderSearchPost(item);
            case 'search-comments':    return this.renderSearchComment(item);
            case 'search-communities': return this.renderSearchCommunity(item);
            case 'search-people':      return this.renderSearchPerson(item);
            default: return null;
        }
    }

    // ── Post card (used by feed pages, subreddit page, profile page) ──────────
    renderPost(post) {
        const isAuthor = this.sessionUserId && post.authorId &&
            String(this.sessionUserId) === String(post.authorId);
        const ago  = timeAgo(post.createdAt);
        const card = document.createElement('div');
        card.className = 'post-card';
        card.style.position = 'relative';

        const isProfilePage   = document.body.classList.contains('profile-page');
        const isSubredditPage = document.body.classList.contains('subreddit-page');

        const logoHtml = post.subredditLogoUrl
            ? `<div class="post-community-icon" style="background-image:url('${esc(post.subredditLogoUrl)}');background-size:cover;background-position:center;"></div>`
            : `<div class="post-community-icon">${esc((post.subredditName || 'r')[0].toUpperCase())}</div>`;

        const menuHtml = isAuthor ? `
            <div class="post-options">
                <button class="menu-btn" onclick="toggleMenu(event,this)">&#8942;</button>
                <div class="dropdown-menu">
                    <a href="/posts/edit/${post.id}">Edit Post</a>
                    <a href="/posts/delete/${post.id}" class="danger"
                       onclick="return confirm('Delete this post permanently?')">Delete Post</a>
                </div>
            </div>` : '';

        let contentHtml = '';
        if (post.postType === 'TEXT' && post.content) {
            contentHtml = `<div class="post-preview">${post.content}</div>`;
        } else if (post.postType === 'LINK' && post.linkURL) {
            contentHtml = `<div class="post-link-url"><a href="${esc(post.linkURL)}" target="_blank" rel="noopener">${esc(post.linkURL)}</a></div>`;
        }

        // ── Vote state (userVote may be 1, -1, 0, or absent from older API responses)
        const userVote   = post.userVote || 0;
        const upActive   = userVote === 1  ? ' active' : '';
        const downActive = userVote === -1 ? ' active' : '';

        let voteColHtml   = '';
        let voteGroupHtml = '';

        let prefix = 'track';
        if (isProfilePage) {
            const votePrefix = this.extraParams.includes('tab=posts')    ? 'pt'
                : this.extraParams.includes('tab=overview') ? 'ov'
                    : 'uv';
            prefix = votePrefix;
            voteColHtml = `
                <div class="vote-col">
                    <button class="vote-btn up${upActive}" id="${votePrefix}-up-${post.id}" onclick="vote(${post.id}, 1, '${votePrefix}')">
                        <svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 4l8 8H4z"/></svg>
                    </button>
                    <span class="vote-count" id="${votePrefix}-up-count-${post.id}">${post.upvoteCount}</span>
                    <button class="vote-btn down${downActive}" id="${votePrefix}-down-${post.id}" onclick="vote(${post.id}, -1, '${votePrefix}')">
                        <svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 20l-8-8h16z"/></svg>
                    </button>
                    <span class="vote-count" id="${votePrefix}-down-count-${post.id}">${post.downvoteCount}</span>
                </div>`;
        } else {
            voteGroupHtml = `
                <div class="action-vote-group">
                    <button class="vote-btn${upActive}" id="upvote-btn-${post.id}"
                            onclick="vote(${post.id},1)" title="Upvote">▲</button>
                    <span class="vote-count" id="upvote-count-${post.id}">${post.upvoteCount}</span>
                    <button class="vote-btn${downActive}" id="downvote-btn-${post.id}"
                            onclick="vote(${post.id},-1)" title="Downvote">▼</button>
                    <span class="vote-count" id="downvote-count-${post.id}">${post.downvoteCount}</span>
                </div>`;
        }

        // ── Media carousel
        let mediaHtml = '';
        if (post.media && post.media.length > 0) {
            const carouselId = isProfilePage ? `${prefix}-${post.id}` : `${post.id}`;
            const trackId    = `track-${carouselId}`;

            const slides = post.media.map(m => {
                if (m.type === 'VIDEO') {
                    return `<div class="carousel-slide">` +
                        `<video src="${esc(m.url)}" muted controls ` +
                        `style="width:100%;height:100%;max-height:480px;object-fit:contain;display:block;background:#000;" ` +
                        `preload="metadata"></video>` +
                        `</div>`;
                }
                return `<div class="carousel-slide"><img src="${esc(m.url)}" alt="media"></div>`;
            }).join('');

            const nav = post.media.length > 1 ? `
                <button class="carousel-btn carousel-btn-prev" onclick="carouselPrev('${carouselId}')">&#8249;</button>
                <button class="carousel-btn carousel-btn-next" onclick="carouselNext('${carouselId}')">&#8250;</button>
                <div class="carousel-dots" id="dots-${carouselId}">
                    ${post.media.map((_, i) =>
                `<span class="dot${i === 0 ? ' active' : ''}" onclick="carouselGoto('${carouselId}',${i})"></span>`
            ).join('')}
                </div>` : '';

            mediaHtml = `<div class="media-carousel" data-post-id="${post.id}">
                <div class="carousel-track" id="${trackId}">${slides}</div>${nav}
            </div>`;
        }

        // ── Meta row
        let metaHtml = '';
        if (isProfilePage) {
            metaHtml = `
                <div class="post-meta">
                    <span>Posted by
                        <a href="/u/${esc(post.authorUsername)}">u/${esc(post.authorUsername)}</a>
                    </span>
                    <span>${ago}</span>
                </div>`;
        } else if (isSubredditPage) {
            metaHtml = `
                <div class="post-meta">
                    <span>Posted</span>
                    <span class="post-author">${esc(post.authorUsername)}</span>
                    <span>${ago}</span>
                </div>
                <div class="post-meta">
                    <span>Author:</span>
                    <a href="/u/${esc(post.authorUsername)}">u/${esc(post.authorUsername)}</a>
                </div>`;
        } else {
            metaHtml = `
                <div class="post-meta">
                    ${logoHtml}
                    <span class="post-community">r/${esc(post.subredditName || 'general')}</span>
                    <span class="post-meta-dot">•</span>
                    <span class="post-time-ago">${ago}</span>
                </div>`;
        }

        // ── Title
        let titleHtml = '';
        if (isProfilePage) {
            titleHtml = `<a href="/posts/${post.id}" class="post-title-link">
                            <div class="post-title">${esc(post.title)}</div>
                         </a>`;
        } else {
            titleHtml = `<div class="post-title"><a href="/posts/${post.id}">${esc(post.title)}</a></div>`;
        }

        // ── Footer
        let footerHtml = '';
        if (isProfilePage) {
            footerHtml = `
                <div class="post-footer">
                    <a href="/posts/${post.id}" class="post-action">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                            <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>
                        </svg>
                        Comments
                        <span class="comments-count">${post.commentCount || 0}</span>
                    </a>
                </div>`;
        } else {
            footerHtml = `
                <div class="post-actions">
                    ${voteGroupHtml}
                    <a class="action-btn" href="/posts/${post.id}">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none"
                             stroke="currentColor" stroke-width="2">
                            <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>
                        </svg>
                        Comments
                        <span class="comments-count">${post.commentCount || 0}</span>
                    </a>
                    <button class="action-btn share-btn" onclick="sharePost(${post.id})">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none"
                             stroke="currentColor" stroke-width="2">
                            <circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/>
                            <circle cx="18" cy="19" r="3"/>
                            <line x1="8.59" y1="13.51" x2="15.42" y2="17.49"/>
                            <line x1="15.41" y1="6.51" x2="8.59" y2="10.49"/>
                        </svg>
                        Share
                    </button>
                </div>`;
        }

        const innerHtml = `
            <div class="post-body">
                ${menuHtml}
                ${metaHtml}
                ${titleHtml}
                ${contentHtml}${mediaHtml}
                ${footerHtml}
            </div>`;

        if (isProfilePage) {
            card.innerHTML = `<div class="post-inner">${voteColHtml}${innerHtml}</div>`;
        } else {
            card.innerHTML = innerHtml;
        }

        return card;
    }

    // ── Search result renderers ───────────────────────────────────────────────
    renderSearchPost(p) {
        const div = document.createElement('div');
        div.className = 'result-post';
        const date = p.createdAt
            ? new Date(p.createdAt).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' })
            : '';
        const snippet = (p.content || '').replace(/<[^>]*>/g, '').slice(0, 200);
        div.innerHTML = `
            <div class="result-post-meta">
                <span>r/<a href="/subreddits/r/${esc(p.subredditName)}">${esc(p.subredditName)}</a></span>
                <span>·</span>
                <span>Posted by <a href="/u/${esc(p.authorUsername)}">u/${esc(p.authorUsername)}</a></span>
                <span>·</span><span>${date}</span>
            </div>
            <a class="result-post-title" href="/posts/${p.id}">${esc(p.title)}</a>
            ${snippet ? `<div class="result-post-snippet">${highlight(snippet, this.searchQuery)}</div>` : ''}
            <div class="result-post-stats"><span>▲ ${p.upvoteCount} upvotes</span></div>`;
        return div;
    }

    renderSearchComment(c) {
        const div = document.createElement('div');
        div.className = 'result-comment';
        const date = c.createdAt
            ? new Date(c.createdAt).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' })
            : '';
        div.innerHTML = `
            <a class="result-comment-post-title" href="/posts/${c.postId}">${esc(c.postTitle)}</a>
            <div class="result-comment-post-meta">in <a href="/subreddits/r/${esc(c.subredditName)}">r/${esc(c.subredditName)}</a></div>
            <div class="result-comment-body">${highlight(esc(c.text), this.searchQuery)}</div>
            <div class="result-comment-footer">
                <span>by <a href="/u/${esc(c.authorUsername)}">u/${esc(c.authorUsername)}</a></span>
                <span>·</span><span>${date}</span>
                <span>·</span><a href="/posts/${c.postId}">View in context →</a>
            </div>`;
        return div;
    }

    renderSearchCommunity(s) {
        const a = document.createElement('a');
        a.className = 'result-community';
        a.href = `/subreddits/r/${esc(s.name)}`;
        const avatar = s.logoUrl
            ? `<img src="${esc(s.logoUrl)}" alt="${esc(s.name)}">`
            : `<span>${esc(s.name[0].toUpperCase())}</span>`;
        a.innerHTML = `
            <div class="community-avatar">${avatar}</div>
            <div class="community-info">
                <div class="community-name">r/${esc(s.name)}</div>
                <div class="community-desc">${esc(s.description || 'No description')}</div>
            </div>
            <div class="community-members">${s.memberCount} members</div>`;
        return a;
    }

    renderSearchPerson(u) {
        const a = document.createElement('a');
        a.className = 'result-person';
        a.href = `/u/${esc(u.username)}`;
        const avatar = u.profileImageUrl
            ? `<img src="${esc(u.profileImageUrl)}" alt="${esc(u.username)}">`
            : `<span>${esc(u.username[0].toUpperCase())}</span>`;
        a.innerHTML = `
            <div class="person-avatar">${avatar}</div>
            <div class="person-info">
                <div class="person-username">${esc(u.username)}</div>
                <div class="person-handle">u/${esc(u.username)}</div>
                ${u.bio ? `<div class="person-bio">${esc(u.bio)}</div>` : ''}
            </div>`;
        return a;
    }
}

// ── Utility functions ────────────────────────────────────────────────────────

function esc(str) {
    if (str == null) return '';
    return String(str)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}

function highlight(text, query) {
    if (!query) return text;
    const escaped = query.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    return text.replace(new RegExp('(' + escaped + ')', 'gi'), '<mark>$1</mark>');
}

function timeAgo(iso) {
    if (!iso) return '';
    const diff = Math.floor((Date.now() - new Date(iso).getTime()) / 1000);
    if (diff < 60)    return `${diff}s ago`;
    if (diff < 3600)  return `${Math.floor(diff / 60)}m ago`;
    if (diff < 86400) return `${Math.floor(diff / 3600)}h ago`;
    return `${Math.floor(diff / 86400)}d ago`;
}