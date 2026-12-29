import { fireEvent, render, screen } from '@testing-library/react';
import axios from 'axios';
import { MemoryRouter } from 'react-router-dom';
import MainPage from './pages/MainPage';

jest.mock('axios');

// Jest cannot load the movie slider, so replace it with plain boxes
jest.mock('swiper', () => ({ Pagination: {} }), { virtual: true });
jest.mock('swiper/react', () => ({
  Swiper: ({ children }) => <div>{children}</div>,
  SwiperSlide: ({ children }) => <div>{children}</div>,
}), { virtual: true });
jest.mock('swiper/css', () => ({}), { virtual: true });
jest.mock('swiper/css/pagination', () => ({}), { virtual: true });

const answers = {
  '/api/movie/movies/displayingMovies': [{ movieId: 1, movieName: 'Sintel' }],
  '/api/movie/movies/comingSoonMovies': [{ movieId: 2, movieName: 'Spring' }],
};

beforeEach(() => {
  axios.get.mockImplementation(url => Promise.resolve({ data: answers[url] }));
  render(<MemoryRouter><MainPage /></MemoryRouter>);
});

test('shows the movies that are in cinemas', async () => {
  expect(await screen.findByText('Sintel')).toBeInTheDocument();
  expect(screen.queryByText('Spring')).not.toBeInTheDocument();
});

test('shows the coming soon movies after a click on that tab', async () => {
  await screen.findByText('Sintel');
  fireEvent.click(screen.getByText('Yakında'));
  expect(await screen.findByText('Spring')).toBeInTheDocument();
});
